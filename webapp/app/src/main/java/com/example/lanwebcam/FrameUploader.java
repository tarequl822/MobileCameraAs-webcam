package com.example.lanwebcam;

import android.util.Log;

import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class FrameUploader {
    private final String uploadUrl;
    private final  OkHttpClient client;
    private final BlockingQueue<byte[]> queue;
    private final ExecutorService worker;

    public FrameUploader(String uploadUrl) {
        this.uploadUrl = uploadUrl;
        this.client = new OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .writeTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build();
        this.queue = new ArrayBlockingQueue<>(3); // small buffer, drop if slow
        this.worker = Executors.newSingleThreadExecutor();
        this.worker.execute(this::loop);
    }

    public void enqueue(byte[] jpeg) {
        // drop frame if queue is full to keep latency low
        if (!queue.offer(jpeg)) {
            queue.poll();
            queue.offer(jpeg);
        }
    }

    private void loop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                byte[] jpeg = queue.take();

                RequestBody body = RequestBody.create(jpeg, MediaType.parse("image/jpeg"));
                Request request = new Request.Builder()
                        .url(uploadUrl)
                        .post(body)
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    int code = response.code();
                    String responseBody = response.body() != null ? response.body().string() : "null";

                    Log.d("UPLOAD", "Response code: " + code);
                    Log.d("UPLOAD", "Response body: " + responseBody);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                Log.e("UPLOAD", "Upload failed: " + e.getMessage(), e);
            }
        }
    }


    public void shutdown() {
        worker.shutdownNow();
    }
}