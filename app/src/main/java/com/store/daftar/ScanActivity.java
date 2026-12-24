package com.store.daftar;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.*;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.*;

public class ScanActivity extends ComponentActivity {
  private PreviewView preview;
  private LinearLayout choices;
  private final BarcodeScanner bars = BarcodeScanning.getClient();
  private final TextRecognizer ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
  private final Map<String, Integer> seen = new HashMap<>();
  private final Set<String> shown = new HashSet<>();

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    TextView hint = new TextView(this);
    hint.setText("وجّه الكاميرا نحو الرمز أو الرقم، ثم طابقه واضغط عليه");
    hint.setPadding(32, 64, 32, 24);
    preview = new PreviewView(this);
    choices = new LinearLayout(this);
    choices.setOrientation(LinearLayout.VERTICAL);
    root.addView(hint);
    root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));
    root.addView(choices);
    setContentView(root);
    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) start();
    else requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
  }

  @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) {
    super.onRequestPermissionsResult(c, p, g);
    if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) start();
    else finish();
  }

  private void start() {
    ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
    f.addListener(() -> {
      try {
        Preview view = new Preview.Builder().build();
        view.setSurfaceProvider(preview.getSurfaceProvider());
        ImageAnalysis analysis = new ImageAnalysis.Builder()
            .setTargetResolution(new android.util.Size(720, 1280)).build();
        analysis.setAnalyzer(getMainExecutor(), this::read);
        f.get().bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, view, analysis);
      } catch (Exception e) {
        Toast.makeText(this, "تعذر فتح الكاميرا", Toast.LENGTH_LONG).show();
        finish();
      }
    }, getMainExecutor());
  }

  @androidx.annotation.OptIn(markerClass = ExperimentalGetImage.class)
  private void read(ImageProxy frame) {
    if (frame.getImage() == null) { frame.close(); return; }
    InputImage img = InputImage.fromMediaImage(frame.getImage(), frame.getImageInfo().getRotationDegrees());
    bars.process(img).addOnCompleteListener(t -> {
      if (t.isSuccessful() && !t.getResult().isEmpty()) {
        for (Barcode c : t.getResult()) offer(c.getRawValue(), "رمز: ");
        frame.close();
        return;
      }
      ocr.process(img).addOnSuccessListener(text -> {
        for (Text.TextBlock block : text.getTextBlocks())
          for (Text.Line line : block.getLines()) {
            String s = line.getText().replaceAll("[\\s-]", "");
            if (!s.matches(".*\\d{4,}.*") || !s.matches("[0-9OIl]{5,30}")) continue;
            s = s.replace('O', '0').replace('I', '1').replace('l', '1');
            int count = seen.merge(s, 1, Integer::sum);
            if (count >= 3) offer(s, "رقم: ");
          }
      }).addOnCompleteListener(x -> frame.close());
    });
  }

  private void offer(String code, String label) {
    if (code == null || shown.size() >= 4 || !shown.add(code)) return;
    Button btn = new Button(this);
    btn.setText(label + code);
    btn.setTextSize(20);
    btn.setOnClickListener(v -> {
      setResult(RESULT_OK, new Intent().putExtra("code", code));
      finish();
    });
    choices.addView(btn);
    if (shown.size() == 4) {
      Button again = new Button(this);
      again.setText("مسح من جديد");
      again.setOnClickListener(v -> { seen.clear(); shown.clear(); choices.removeAllViews(); });
      choices.addView(again);
    }
  }

  @Override protected void onDestroy() {
    super.onDestroy();
    bars.close();
    ocr.close();
  }
}
