package com.example.lanwebcam;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import androidx.camera.core.ImageProxy;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class YuvToJpeg {

    public static byte[] imageToJpeg(ImageProxy image, int jpegQuality) {
        if (image == null || image.getFormat() != ImageFormat.YUV_420_888)
            return null;

        ImageProxy.PlaneProxy[] planes = image.getPlanes();
        int width = image.getWidth();
        int height = image.getHeight();

        // Convert to NV21
        byte[] nv21 = yuv420888ToNv21(planes, width, height);
        if (nv21 == null) return null;

        // Compress to JPEG
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        YuvImage yuv = new YuvImage(nv21, ImageFormat.NV21, width, height, null);
        boolean ok = yuv.compressToJpeg(new Rect(0, 0, width, height), jpegQuality, out);
        return ok ? out.toByteArray() : null;
    }

    private static byte[] yuv420888ToNv21(ImageProxy.PlaneProxy[] planes, int width, int height) {
        ByteBuffer yBuf = planes[0].getBuffer();
        ByteBuffer uBuf = planes[1].getBuffer();
        ByteBuffer vBuf = planes[2].getBuffer();

        int ySize = yBuf.remaining();
        int uSize = uBuf.remaining();
        int vSize = vBuf.remaining();

        byte[] nv21 = new byte[ySize + uSize + vSize];

        // Copy Y
        yBuf.get(nv21, 0, ySize);

        // V and U are swapped for NV21 (VU interleaved)
        // ImageProxy planes are usually: 0=Y, 1=U, 2=V
        // We'll interleave V and U
        byte[] uBytes = new byte[uSize];
        byte[] vBytes = new byte[vSize];
        uBuf.get(uBytes);
        vBuf.get(vBytes);

        // Interleave VU
        int pos = ySize;
        for (int i = 0; i < Math.min(uBytes.length, vBytes.length); i++) {
            nv21[pos++] = vBytes[i];
            nv21[pos++] = uBytes[i];
        }
        return nv21;
    }
}