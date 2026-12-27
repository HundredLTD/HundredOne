package work.hund.one;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.util.Size;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Лёгкий нативный сканер QR-кодов на Camera2 + ZXing без сторонних библиотек */
public class CameraScan extends Activity {
 TextureView preview;
 CameraDevice camera;
 CameraCaptureSession session;
 ImageReader reader;
 HandlerThread bgThread;
 Handler bgHandler;
 CaptureRequest.Builder reqBuilder;
 String cameraId;
 boolean torchOn, found;
 long lastScanMs;
 byte[] yBuf, rowBuf;
 int accent = 0xff58efb9;
 final QRCodeReader qrReader = new QRCodeReader();
 ValueAnimator scanAnim;
 ScanOverlay overlay;

 int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }

 protected void onCreate(Bundle b) {
  super.onCreate(b);
  accent = getIntent().getIntExtra("accent", 0xff58efb9);
  getWindow().setStatusBarColor(Color.TRANSPARENT);
  getWindow().setNavigationBarColor(Color.TRANSPARENT);

  FrameLayout root = new FrameLayout(this);
  root.setBackgroundColor(Color.BLACK);

  preview = new TextureView(this);
  root.addView(preview, new FrameLayout.LayoutParams(-1, -1));

  overlay = new ScanOverlay(this, accent);
  root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));

  // Верхняя панель
  LinearLayout top = new LinearLayout(this);
  top.setGravity(Gravity.CENTER_VERTICAL);
  top.setPadding(dp(16), dp(42), dp(16), dp(12));
  ImageView close = makeRoundIcon(Symbol.CLOSE, Color.WHITE, new View.OnClickListener() {
   public void onClick(View v) { finish(); }
  });
  top.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
  TextView title = new TextView(this);
  title.setText("Сканер QR-кода");
  title.setTextSize(18);
  title.setTextColor(Color.WHITE);
  title.setGravity(Gravity.CENTER);
  title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
  final ImageView flash = makeRoundIcon(Symbol.BOLT, Color.WHITE, new View.OnClickListener() {
   public void onClick(View v) { toggleTorch(); }
  });
  top.addView(flash, new LinearLayout.LayoutParams(dp(44), dp(44)));
  root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

  // Нижняя панель
  LinearLayout bottom = new LinearLayout(this);
  bottom.setOrientation(LinearLayout.VERTICAL);
  bottom.setGravity(Gravity.CENTER_HORIZONTAL);
  bottom.setPadding(dp(24), dp(12), dp(24), dp(44));
  TextView hint = new TextView(this);
  hint.setText("Наведи камеру на QR-код подписки или кода");
  hint.setTextSize(14);
  hint.setTextColor(0xddefffff);
  hint.setGravity(Gravity.CENTER);
  hint.setPadding(0, 0, 0, dp(16));
  bottom.addView(hint);

  TextView gallery = new TextView(this);
  gallery.setText("Выбрать из галереи");
  gallery.setTextSize(15);
  gallery.setTextColor(Color.WHITE);
  gallery.setGravity(Gravity.CENTER);
  gallery.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  gallery.setBackground(Glass.pill(0xcc101816, dp(22), Glass.alpha(accent, 150), dp(1)));
  gallery.setPadding(dp(24), dp(13), dp(24), dp(13));
  gallery.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) {
    setResult(RESULT_FIRST_USER);
    finish();
   }
  });
  bottom.addView(gallery, new LinearLayout.LayoutParams(-2, -2));
  root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

  setContentView(root);
 }

 ImageView makeRoundIcon(int kind, int color, View.OnClickListener click) {
  ImageView iv = new ImageView(this);
  iv.setImageDrawable(new Symbol(kind, color, dp(20)));
  iv.setScaleType(ImageView.ScaleType.CENTER);
  iv.setBackground(Glass.pill(0x88000000, dp(22), 0x44ffffff, dp(1)));
  iv.setOnClickListener(click);
  return iv;
 }

 void toggleTorch() {
  if (session == null || reqBuilder == null) return;
  torchOn = !torchOn;
  try {
   reqBuilder.set(CaptureRequest.FLASH_MODE, torchOn ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
   session.setRepeatingRequest(reqBuilder.build(), null, bgHandler);
  } catch (Exception ignored) {}
 }

 protected void onResume() {
  super.onResume();
  bgThread = new HandlerThread("qr-cam");
  bgThread.start();
  bgHandler = new Handler(bgThread.getLooper());
  scanAnim = ValueAnimator.ofFloat(0f, 1f);
  scanAnim.setDuration(1900);
  scanAnim.setRepeatCount(ValueAnimator.INFINITE);
  scanAnim.setRepeatMode(ValueAnimator.REVERSE);
  scanAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
   public void onAnimationUpdate(ValueAnimator a) {
    overlay.linePos = (Float) a.getAnimatedValue();
    overlay.invalidate();
   }
  });
  scanAnim.start();

  if (preview.isAvailable()) openCamera(preview.getWidth(), preview.getHeight());
  else preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
   public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { openCamera(w, h); }
   public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {}
   public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
   public void onSurfaceTextureUpdated(SurfaceTexture st) {}
  });
 }

 protected void onPause() {
  if (scanAnim != null) { scanAnim.cancel(); scanAnim = null; }
  closeCamera();
  if (bgThread != null) {
   bgThread.quitSafely();
   try { bgThread.join(300); } catch (InterruptedException ignored) {}
   bgThread = null;
   bgHandler = null;
  }
  super.onPause();
 }

 private void openCamera(int vw, int vh) {
  try {
   CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
   cameraId = null;
   for (String id : cm.getCameraIdList()) {
    CameraCharacteristics ch = cm.getCameraCharacteristics(id);
    Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
    if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
     cameraId = id;
     break;
    }
   }
   if (cameraId == null && cm.getCameraIdList().length > 0) cameraId = cm.getCameraIdList()[0];
   if (cameraId == null) { finish(); return; }

   CameraCharacteristics ch = cm.getCameraCharacteristics(cameraId);
   StreamConfigurationMap map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
   Size chosen = new Size(640, 480);
   if (map != null) {
    Size[] sizes = map.getOutputSizes(ImageFormat.YUV_420_888);
    if (sizes != null) {
     for (Size s : sizes) {
      if (s.getWidth() >= 640 && s.getWidth() <= 1280 && s.getHeight() <= 960) {
       chosen = s;
       break;
      }
     }
    }
   }

   reader = ImageReader.newInstance(chosen.getWidth(), chosen.getHeight(), ImageFormat.YUV_420_888, 2);
   reader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
    public void onImageAvailable(ImageReader ir) {
     Image img = ir.acquireLatestImage();
     if (img == null) return;
     try {
      long now = SystemClock.elapsedRealtime();
      if (found || now - lastScanMs < 220) return;
      lastScanMs = now;
      int w = img.getWidth(), h = img.getHeight();
      Image.Plane plane = img.getPlanes()[0];
      ByteBuffer buf = plane.getBuffer();
      int rowStride = plane.getRowStride();
      if (yBuf == null || yBuf.length != w * h) yBuf = new byte[w * h]; byte[] yData = yBuf;
      if (rowStride == w) {
       buf.get(yData, 0, Math.min(yData.length, buf.remaining()));
      } else {
       if (rowBuf == null || rowBuf.length < rowStride) rowBuf = new byte[rowStride]; byte[] row = rowBuf;
       for (int y = 0; y < h; y++) {
        int copy = Math.min(w, buf.remaining());
        int read = Math.min(rowStride, buf.remaining());
        buf.get(row, 0, read);
        System.arraycopy(row, 0, yData, y * w, copy);
       }
      }
      String text = decodeYuv(yData, w, h);
      if (text != null && !text.isEmpty()) {
       found = true;
       final String res = text.trim();
       runOnUiThread(new Runnable() {
        public void run() {
         overlay.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
         setResult(RESULT_OK, new Intent().putExtra("qr", res));
         finish();
        }
       });
      }
     } catch (Exception ignored) {
     } finally {
      img.close();
     }
    }
   }, bgHandler);

   final Size previewSize = chosen;
   cm.openCamera(cameraId, new CameraDevice.StateCallback() {
    public void onOpened(CameraDevice cd) {
     camera = cd;
     startSession(previewSize);
    }
    public void onDisconnected(CameraDevice cd) { cd.close(); camera = null; }
    public void onError(CameraDevice cd, int err) { cd.close(); camera = null; }
   }, bgHandler);
  } catch (SecurityException | CameraAccessException e) {
   Toast.makeText(this, "Не удалось открыть камеру", Toast.LENGTH_SHORT).show();
   finish();
  }
 }

 private String decodeYuv(byte[] yData, int w, int h) {
  LuminanceSource src = new PlanarYUVLuminanceSource(yData, w, h, 0, 0, w, h, false);
  try {
   return qrReader.decode(new BinaryBitmap(new HybridBinarizer(src))).getText();
  } catch (ReaderException e) {
   try {
    return qrReader.decode(new BinaryBitmap(new HybridBinarizer(src.invert()))).getText();
   } catch (ReaderException e2) {
    return null;
   }
  } finally {
   qrReader.reset();
  }
 }

 private void startSession(Size size) {
  if (camera == null || !preview.isAvailable()) return;
  try {
   SurfaceTexture st = preview.getSurfaceTexture();
   st.setDefaultBufferSize(size.getWidth(), size.getHeight());
   Surface pSurf = new Surface(st);
   Surface rSurf = reader.getSurface();
   reqBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
   reqBuilder.addTarget(pSurf);
   reqBuilder.addTarget(rSurf);
   reqBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
   camera.createCaptureSession(Arrays.asList(pSurf, rSurf), new CameraCaptureSession.StateCallback() {
    public void onConfigured(CameraCaptureSession s) {
     session = s;
     try {
      session.setRepeatingRequest(reqBuilder.build(), null, bgHandler);
     } catch (Exception ignored) {}
    }
    public void onConfigureFailed(CameraCaptureSession s) {}
   }, bgHandler);
  } catch (Exception ignored) {}
 }

 private void closeCamera() {
  try { if (session != null) { session.close(); session = null; } } catch (Exception ignored) {}
  try { if (camera != null) { camera.close(); camera = null; } } catch (Exception ignored) {}
  try { if (reader != null) { reader.close(); reader = null; } } catch (Exception ignored) {}
 }

 static final class ScanOverlay extends View {
  final int accent;
  float linePos;
  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

  ScanOverlay(android.content.Context ctx, int accent) {
   super(ctx);
   this.accent = accent;
   clear.setColor(0x99000000);
   line.setColor(accent);
   line.setStrokeWidth(5f);
   line.setStrokeCap(Paint.Cap.ROUND);
  }

  final Path scrimPath = new Path();
  final RectF r = new RectF();
  protected void onDraw(Canvas c) {
   float w = getWidth(), h = getHeight();
   float box = Math.min(w, h) * 0.66f;
   float left = (w - box) / 2f;
   float top = (h - box) / 2f - h * 0.04f;
   r.set(left, top, left + box, top + box);
   scrimPath.reset();
   scrimPath.addRect(0, 0, w, h, Path.Direction.CW);
   scrimPath.addRoundRect(r, 34, 34, Path.Direction.CW);
   scrimPath.setFillType(Path.FillType.EVEN_ODD);
   c.drawPath(scrimPath, clear);
   paint.setStyle(Paint.Style.STROKE);
   paint.setColor(accent);
   paint.setStrokeWidth(4f);
   c.drawRoundRect(r, 34, 34, paint);
   float ly = r.top + 28 + (r.height() - 56) * linePos;
   c.drawLine(r.left + 28, ly, r.right - 28, ly, line);
  }
 }
}
