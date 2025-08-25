package com.example.lanwebcam;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Size;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
	private PreviewView previewView;
	private ExecutorService cameraExecutor;
	private FrameUploader frameUploader;

	// TODO: set to your PC's LAN IP and port
	private static final String SERVER_UPLOAD_URL = "http://192.168.0.105:5000/upload";

	private final ActivityResultLauncher<String> requestCameraPermission =
			registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
				if (isGranted) {
					startCamera();
				} else {
					Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show();
				}
			});

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_main);

		previewView = findViewById(R.id.previewView);
		cameraExecutor = Executors.newSingleThreadExecutor();
		frameUploader = new FrameUploader(SERVER_UPLOAD_URL);

		if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
			startCamera();
		} else {
			requestCameraPermission.launch(Manifest.permission.CAMERA);
		}
	}

	private void startCamera() {
		ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
		cameraProviderFuture.addListener(() -> {
			try {
				ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

				Preview preview = new Preview.Builder().build();
				preview.setSurfaceProvider(previewView.getSurfaceProvider());

				ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
						.setTargetResolution(new Size(640, 480)) // tweak for bandwidth/quality
						.setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
						.build();

				imageAnalysis.setAnalyzer(cameraExecutor, image -> {
					// Convert YUV_420_888 to JPEG and upload
					byte[] jpeg = YuvToJpeg.imageToJpeg(image, 80); // 0-100 quality
					if (jpeg != null) {
						frameUploader.enqueue(jpeg);
					}
					image.close();
				});

				CameraSelector cameraSelector = new CameraSelector.Builder()
						.requireLensFacing(CameraSelector.LENS_FACING_BACK)
						.build();

				cameraProvider.unbindAll();
				cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
			} catch (ExecutionException | InterruptedException e) {
				e.printStackTrace();
				Toast.makeText(this, "Failed to start camera", Toast.LENGTH_LONG).show();
			}
		}, ContextCompat.getMainExecutor(this));
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		if (cameraExecutor != null) cameraExecutor.shutdown();
		if (frameUploader != null) frameUploader.shutdown();
	}
}
