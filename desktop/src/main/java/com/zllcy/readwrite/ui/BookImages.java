package com.zllcy.readwrite.ui;

import java.io.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javafx.scene.image.*;

final class BookImages {
    private BookImages() {}

    static Image read(InputStream source,int width,int height) throws IOException {
        var stream=new BufferedInputStream(source);
        stream.mark(12);
        byte[] header=stream.readNBytes(12);
        stream.reset();
        if (header.length<12 || header[0]!='R' || header[1]!='I' || header[2]!='F' || header[3]!='F'
                || header[8]!='W' || header[9]!='E' || header[10]!='B' || header[11]!='P')
            return new Image(stream,width,height,true,true);

        var readers=ImageIO.getImageReadersByFormatName("WebP");
        if (!readers.hasNext()) throw new IOException("WebP 解码器不可用");
        var reader=readers.next();
        try (var input=new MemoryCacheImageInputStream(stream)) {
            reader.setInput(input);
            int w=reader.getWidth(0), h=reader.getHeight(0);
            if ((long)w*h>32_000_000) throw new IOException("WebP 图片尺寸过大");
            var params=reader.getDefaultReadParam();
            int step=Math.max(1,Math.max(w/width,h/height));
            params.setSourceSubsampling(step,step,0,0);
            var bitmap=reader.read(0,params);
            w=bitmap.getWidth();
            h=bitmap.getHeight();
            var image=new WritableImage(w,h);
            image.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),
                    bitmap.getRGB(0,0,w,h,null,0,w),0,w);
            return image;
        } finally { reader.dispose(); }
    }
}
