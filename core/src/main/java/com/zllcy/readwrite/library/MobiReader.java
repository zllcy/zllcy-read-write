package com.zllcy.readwrite.library;

import java.io.*;

import java.nio.charset.*;
import java.nio.file.*;
import java.util.BitSet;
import javax.swing.text.html.*;
import javax.swing.text.html.parser.ParserDelegator;

/** Reads the MOBI 6 text stream in Palm Database record order. */
final class MobiReader {
    private static final int LIMIT = 32 * 1024 * 1024;

    static String read(Path path) throws IOException {
        return read(path,new BitSet());
    }

    static String read(Path path, BitSet links) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(path.toFile(),"r")) {
            file.seek(60);
            if (file.readLong()!=0x424f4f4b4d4f4249L) throw new IOException("不是有效的 MOBI 文件");
            file.seek(76);
            int count=file.readUnsignedShort();
            if (count<2) throw new IOException("MOBI 缺少正文");
            long[] offsets=new long[count+1];
            for (int i=0;i<count;i++) {
                offsets[i]=Integer.toUnsignedLong(file.readInt());
                file.skipBytes(4);
                if (offsets[i]<78L+8L*count || offsets[i]>=file.length() ||
                        (i>0 && offsets[i]<offsets[i-1])) throw new IOException("MOBI 记录偏移无效");
            }
            offsets[count]=file.length();
            file.seek(offsets[0]);
            int compression=file.readUnsignedShort();
            file.skipBytes(2);
            int length=file.readInt(), records=file.readUnsignedShort();
            file.skipBytes(2);
            if (file.readUnsignedShort()!=0) throw new IOException("不支持加密的 MOBI");
            if (compression!=1 && compression!=2) throw new IOException("不支持此 MOBI 压缩方式");
            if (length<=0 || length>LIMIT || records>=count) throw new IOException("MOBI 正文为空或超过 32 MB");
            file.skipBytes(2);
            if (file.readInt()!=0x4d4f4249) throw new IOException("缺少 MOBI 头");
            int headerLength=file.readInt();
            file.skipBytes(4);
            Charset charset=switch(file.readInt()) {
                case 65001 -> StandardCharsets.UTF_8;
                case 1252 -> Charset.forName("windows-1252");
                case 936 -> Charset.forName("GB18030");
                default -> throw new IOException("不支持此 MOBI 字符编码");
            };
            file.skipBytes(4);
            int version=file.readInt();
            if (version>8) throw new IOException("暂不支持该 Kindle 版本");
            int flags=0;
            if (headerLength>=228 && offsets[1]-offsets[0]>=244) {
                file.seek(offsets[0]+242);
                flags=file.readUnsignedShort();
            }
            byte[] text=new byte[length];
            int pos=0;
            for (int i=1;i<=records && pos<length;i++) {
                long size=offsets[i+1]-offsets[i];
                if (size>1024*1024) throw new IOException("MOBI 记录过大");
                byte[] data=new byte[(int)size];
                file.seek(offsets[i]);
                file.readFully(data);
                int end=data.length;
                for (int bits=flags>>1;bits!=0;bits>>=1) {
                    if ((bits&1)==0) continue;
                    int extra=0;
                    for (int j=0;j<4 && j<end;j++) {
                        int b=data[end-1-j]&255;
                        extra|=(b&127)<<(7*j);
                        if ((b&128)!=0) break;
                    }
                    if (extra<=0 || extra>end) throw new IOException("MOBI 附加数据无效");
                    end-=extra;
                }
                if ((flags&1)!=0 && end>0) end-=(data[end-1]&3)+1;
                int start=pos;
                for (int j=0;j<end && pos<length;) {
                    int b=data[j++]&255;
                    if (compression==1 || b==0 || (b>=9 && b<128)) text[pos++]=(byte)b;
                    else if (b<=8) {
                        if (j+b>end || pos+b>length) throw new IOException("PalmDOC 字面量无效");
                        System.arraycopy(data,j,text,pos,b);
                        j+=b;
                        pos+=b;
                    } else if (b>=192) {
                        text[pos++]=32;
                        if (pos<length) text[pos++]=(byte)(b^128);
                    } else {
                        if (j>=end) throw new IOException("PalmDOC 数据截断");
                        int pair=((b&63)<<8)|(data[j++]&255);
                        int distance=pair>>3;
                        if (distance==0 || distance>pos-start) throw new IOException("PalmDOC 引用无效");
                        for (int k=0;k<(pair&7)+3 && pos<length;k++) {
                            text[pos]=text[pos-distance];
                            pos++;
                        }
                    }
                }
            }
            if (pos!=length) throw new IOException("MOBI 正文不完整");
            StringBuilder out=new StringBuilder();
            new ParserDelegator().parse(new InputStreamReader(new ByteArrayInputStream(text),charset),
                    new HTMLEditorKit.ParserCallback() {
                        private boolean navigation;
                        @Override public void handleStartTag(HTML.Tag t,javax.swing.text.MutableAttributeSet a,int at) {
                            if (t==HTML.Tag.A) navigation=a.isDefined(HTML.Attribute.HREF) || a.isDefined("filepos");
                        }
                        @Override public void handleText(char[] chars,int at) {
                            if (navigation) links.set(out.length(),out.length()+chars.length);
                            out.append(chars);
                        }
                        @Override public void handleEndTag(HTML.Tag t,int at) {
                            if (t==HTML.Tag.A) navigation=false;
                            if (t.isBlock()) out.append('\n');
                        }
                        @Override public void handleSimpleTag(HTML.Tag t,javax.swing.text.MutableAttributeSet a,int at) {
                            if (t==HTML.Tag.BR) out.append('\n');
                        }
                    },true);
            if (out.toString().isBlank()) throw new IOException("未找到 MOBI 正文");
            return out.toString();
        }
    }
}
