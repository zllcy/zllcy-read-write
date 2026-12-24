package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.library.Library;
import org.apache.pdfbox.io.RandomAccessRead;
import org.apache.pdfbox.io.RandomAccessReadView;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** One seekable source for PDFBox, EPUB ZIP entries and Kindle records. */
final class DavBookInput implements SeekableByteChannel, RandomAccessRead {
    private static final int BLOCK=16*1024;
    private static final Pattern RANGE=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)",Pattern.CASE_INSENSITIVE);
    private final Library client;
    private final Library.Book book;
    private final Map<Long,byte[]> blocks=new LinkedHashMap<>(64,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long,byte[]> eldest) {
            return size()>512;
        }
    };
    private long size=-1, position;
    private String etag;
    private boolean closed;
    private SeekableByteChannel fallback;
    private final Map<Long,Long> offsets=new HashMap<>();
    private SeekableByteChannel spool;
    private long next=-1;

    DavBookInput(Library client, Library.Book book) throws IOException {
        this.client=client;
        this.book=book;
        try { load(0); }
        catch(IOException | RuntimeException e) { close(); throw e; }
    }

    private void load(long start) throws IOException {
        int window=book.type().equals("pdf") && start!=next ? BLOCK : 8*BLOCK;
        long end=size<0?window-1:Math.min(start+window-1,size-1);
        for(long i=start+BLOCK;i<=end;i+=BLOCK) {
            if(offsets.containsKey(i)) { end=i-1; break; }
        }
        var response=client.range(book,start,end);
        try(var in=response.body()) {
            // A server ignoring Range already sent the whole response. Reuse it, never issue a second GET.
            if(response.statusCode()==200 && size<0) {
                Path tmp=Files.createTempFile("zllcy-cover-",".tmp");
                try {
                    size=Files.copy(in,tmp,StandardCopyOption.REPLACE_EXISTING);
                    fallback=Files.newByteChannel(tmp,StandardOpenOption.READ,StandardOpenOption.DELETE_ON_CLOSE);
                } catch(IOException ex) {
                    Files.deleteIfExists(tmp);
                    throw ex;
                }
                return;
            }
            if(response.statusCode()!=206) throw new IOException("WebDAV Range HTTP "+response.statusCode());
            var range=RANGE.matcher(response.headers().firstValue("Content-Range").orElse(""));
            if(!range.matches()) throw new IOException("WebDAV 未返回有效分段范围");
            long total=Long.parseLong(range.group(3));
            long last=Long.parseLong(range.group(2));
            String tag=response.headers().firstValue("ETag").orElse("");
            if(total<=start || Long.parseLong(range.group(1))!=start || last!=Math.min(end,total-1)
                    || (size>=0 && (size!=total || !tag.equals(etag))))
                throw new IOException("WebDAV 文件已变化或分段范围错误");
            int length=(int)(last-start+1);
            byte[] bytes=in.readNBytes(length+1);
            if(bytes.length!=length) throw new IOException("WebDAV 分段长度错误");
            size=total;
            etag=tag;
            next=last+1;
            // Keep evicted blocks on disk until this cover finishes. PDF parsers
            // often revisit the same offsets after reading the cross-reference table.
            if(spool==null) {
                Path tmp=Files.createTempFile("zllcy-ranges-",".tmp");
                spool=Files.newByteChannel(tmp,StandardOpenOption.READ,StandardOpenOption.WRITE,
                        StandardOpenOption.DELETE_ON_CLOSE);
            }
            long pos=spool.size();
            spool.position(pos);
            var buffer=ByteBuffer.wrap(bytes);
            while(buffer.hasRemaining()) spool.write(buffer);
            for(int i=0;i<length;i+=BLOCK) {
                offsets.put(start+i,pos+i);
                blocks.put(start+i,Arrays.copyOfRange(bytes,i,Math.min(length,i+BLOCK)));
            }
        }
    }

    private byte[] block() throws IOException {
        if(closed) throw new ClosedChannelException();
        long start=position-position%BLOCK;
        if(!blocks.containsKey(start)) {
            if(fallback==null && !offsets.containsKey(start)) load(start);
            else {
                ByteBuffer buffer=ByteBuffer.allocate((int)Math.min(BLOCK,size-start));
                var file=fallback==null?spool:fallback;
                file.position(fallback==null?offsets.get(start):start);
                while(buffer.hasRemaining()) if(file.read(buffer)<0) throw new EOFException();
                blocks.put(start,buffer.array());
            }
        }
        return blocks.get(start);
    }

    @Override public int read() throws IOException {
        if(isEOF()) return -1;
        return block()[(int)(position++%BLOCK)]&255;
    }

    @Override public int read(byte[] bytes,int off,int len) throws IOException {
        return read(ByteBuffer.wrap(bytes,off,len));
    }

    @Override public int read(ByteBuffer dst) throws IOException {
        if(!dst.hasRemaining()) return 0;
        if(isEOF()) return -1;
        int initial=dst.remaining();
        while(dst.hasRemaining() && !isEOF()) {
            byte[] data=block();
            int offset=(int)(position%BLOCK);
            int n=Math.min(data.length-offset,dst.remaining());
            dst.put(data,offset,n);
            position+=n;
        }
        return initial-dst.remaining();
    }

    @Override public DavBookInput position(long pos) throws IOException {
        if(pos<0) throw new IOException("Negative position");
        position=pos;
        return this;
    }
    @Override public long position() { return position; }
    @Override public boolean isOpen() { return !closed; }
    @Override public boolean isClosed() { return closed; }
    @Override public long getPosition() { return position; }
    @Override public long length() { return size; }
    @Override public long size() { return size; }
    @Override public boolean isEOF() { return position>=size; }
    @Override public void seek(long pos) throws IOException { position(pos); }
    @Override public int write(ByteBuffer src) { throw new NonWritableChannelException(); }
    @Override public SeekableByteChannel truncate(long n) { throw new NonWritableChannelException(); }
    @Override public RandomAccessReadView createView(long start,long length) {
        return new RandomAccessReadView(this,start,length);
    }
    @Override public void close() throws IOException {
        closed=true;
        blocks.clear();
        if(fallback!=null) fallback.close();
        if(spool!=null) spool.close();
    }
}
