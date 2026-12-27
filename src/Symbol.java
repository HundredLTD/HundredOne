package work.hund.one;
import android.graphics.*;
import android.graphics.drawable.Drawable;

final class Symbol extends Drawable {
 static final int POWER = 0, GLOBE = 1, CARD = 2, SLIDERS = 3, LAYERS = 5,
  REFRESH = 6, MORE = 7, SPEED = 8, CHEV_DOWN = 9, CHEV_UP = 10,
  CHEV_RIGHT = 11, PLUS = 12, CHECK = 13, STAR = 14, SEARCH = 15,
  KEY = 16, QR = 17, LINK = 18, PALETTE = 19, IMAGE = 20, APPS = 21,
  SHIELD = 22, CLOSE = 23, STAR_FILL = 24, BOLT = 25, INFO = 26,
  EXT = 27, TRASH = 28, EDIT = 29, TYPE = 30, LOCK = 31;

 final int kind, size;
 final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

 Symbol(int k, int c, int s) {
  kind = k;
  size = s;
  p.setColor(c);
  p.setStrokeWidth(1.8f);
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeCap(Paint.Cap.ROUND);
  p.setStrokeJoin(Paint.Join.ROUND);
  setBounds(0, 0, s, s);
 }

 public void draw(Canvas c) {
  c.save();
  c.translate(getBounds().left, getBounds().top);
  c.scale(size / 24f, size / 24f);
  if (kind == POWER || kind == 4) {
   c.drawArc(3.5f, 3.5f, 20.5f, 20.5f, 305, 290, false, p);
   c.drawLine(12, 2.5f, 12, 11.5f, p);
  } else if (kind == GLOBE) {
   c.drawCircle(12, 12, 9, p);
   c.drawOval(8, 3, 16, 21, p);
   c.drawLine(3.2f, 12, 20.8f, 12, p);
  } else if (kind == CARD) {
   c.drawRoundRect(2.5f, 5, 21.5f, 19, 3, 3, p);
   c.drawLine(2.5f, 10, 21.5f, 10, p);
   c.drawLine(6, 15, 10.5f, 15, p);
  } else if (kind == LAYERS) {
   c.drawLine(12, 3, 21, 7.5f, p);
   c.drawLine(21, 7.5f, 12, 12, p);
   c.drawLine(12, 12, 3, 7.5f, p);
   c.drawLine(3, 7.5f, 12, 3, p);
   c.drawLine(3, 12, 12, 16.5f, p);
   c.drawLine(12, 16.5f, 21, 12, p);
   c.drawLine(3, 16.5f, 12, 21, p);
   c.drawLine(12, 21, 21, 16.5f, p);
  } else if (kind == REFRESH) {
   c.drawArc(4, 4, 20, 20, 20, 305, false, p);
   c.drawLine(19.5f, 3.5f, 19.5f, 8.5f, p);
   c.drawLine(14.5f, 8.5f, 19.5f, 8.5f, p);
  } else if (kind == MORE) {
   p.setStyle(Paint.Style.FILL);
   c.drawCircle(5.5f, 12, 1.5f, p);
   c.drawCircle(12, 12, 1.5f, p);
   c.drawCircle(18.5f, 12, 1.5f, p);
   p.setStyle(Paint.Style.STROKE);
  } else if (kind == SPEED) {
   c.drawArc(3, 5, 21, 23, 155, 230, false, p);
   c.drawLine(12, 14, 16.5f, 9.5f, p);
   c.drawCircle(12, 14, 1.2f, p);
  } else if (kind == CHEV_DOWN) {
   c.drawLine(6, 9.5f, 12, 15.5f, p);
   c.drawLine(12, 15.5f, 18, 9.5f, p);
  } else if (kind == CHEV_UP) {
   c.drawLine(6, 14.5f, 12, 8.5f, p);
   c.drawLine(12, 8.5f, 18, 14.5f, p);
  } else if (kind == CHEV_RIGHT) {
   c.drawLine(9.5f, 6, 15.5f, 12, p);
   c.drawLine(15.5f, 12, 9.5f, 18, p);
  } else if (kind == PLUS) {
   c.drawLine(12, 5, 12, 19, p);
   c.drawLine(5, 12, 19, 12, p);
  } else if (kind == CHECK) {
   c.drawLine(4.5f, 12.5f, 9.5f, 17.5f, p);
   c.drawLine(9.5f, 17.5f, 19.5f, 7, p);
  } else if (kind == STAR || kind == STAR_FILL) {
   Path star = new Path();
   for (int i = 0; i < 10; i++) {
    double a = Math.toRadians(i * 36 - 90);
    float r = i % 2 == 0 ? 9f : 4f;
    float x = (float) (12 + Math.cos(a) * r);
    float y = (float) (12 + Math.sin(a) * r);
    if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
   }
   star.close();
   if (kind == STAR_FILL) p.setStyle(Paint.Style.FILL);
   c.drawPath(star, p);
   p.setStyle(Paint.Style.STROKE);
  } else if (kind == SEARCH) {
   c.drawCircle(10.5f, 10.5f, 6.5f, p);
   c.drawLine(15.5f, 15.5f, 20, 20, p);
  } else if (kind == KEY) {
   c.drawCircle(8, 14, 4, p);
   c.drawLine(11, 11, 19, 3, p);
   c.drawLine(16, 6, 19, 9, p);
   c.drawLine(19, 3, 21.5f, 5.5f, p);
  } else if (kind == QR) {
   c.drawRoundRect(3, 3, 10, 10, 1.5f, 1.5f, p);
   c.drawRoundRect(14, 3, 21, 10, 1.5f, 1.5f, p);
   c.drawRoundRect(3, 14, 10, 21, 1.5f, 1.5f, p);
   c.drawLine(14, 14, 17, 14, p);
   c.drawLine(20.5f, 14, 20.5f, 20.5f, p);
   c.drawLine(14, 20.5f, 17.5f, 20.5f, p);
  } else if (kind == LINK) {
   c.drawArc(3, 7, 13, 17, 90, 180, false, p);
   c.drawArc(11, 7, 21, 17, 270, 180, false, p);
   c.drawLine(8, 12, 16, 12, p);
  } else if (kind == PALETTE) {
   c.drawCircle(12, 12, 9, p);
   p.setStyle(Paint.Style.FILL);
   c.drawCircle(8, 10, 1.2f, p);
   c.drawCircle(12, 7.5f, 1.2f, p);
   c.drawCircle(16, 10.5f, 1.2f, p);
   c.drawCircle(10, 15.5f, 1.2f, p);
   p.setStyle(Paint.Style.STROKE);
  } else if (kind == IMAGE) {
   c.drawRoundRect(3, 4.5f, 21, 19.5f, 2.5f, 2.5f, p);
   c.drawCircle(8.5f, 9.5f, 1.5f, p);
   c.drawLine(4, 17, 10, 11.5f, p);
   c.drawLine(10, 11.5f, 14, 15, p);
   c.drawLine(14, 15, 17, 12.5f, p);
   c.drawLine(17, 12.5f, 20, 17, p);
  } else if (kind == APPS) {
   c.drawRoundRect(3.5f, 3.5f, 10, 10, 2, 2, p);
   c.drawRoundRect(14, 3.5f, 20.5f, 10, 2, 2, p);
   c.drawRoundRect(3.5f, 14, 10, 20.5f, 2, 2, p);
   c.drawRoundRect(14, 14, 20.5f, 20.5f, 2, 2, p);
  } else if (kind == SHIELD) {
   Path sh = new Path();
   sh.moveTo(12, 2.5f);
   sh.lineTo(20, 6);
   sh.lineTo(19, 13.5f);
   sh.quadTo(17, 19, 12, 21.5f);
   sh.quadTo(7, 19, 5, 13.5f);
   sh.lineTo(4, 6);
   sh.close();
   c.drawPath(sh, p);
  } else if (kind == CLOSE) {
   c.drawLine(6, 6, 18, 18, p);
   c.drawLine(18, 6, 6, 18, p);
  } else if (kind == BOLT) {
   Path bt = new Path();
   bt.moveTo(13, 2.5f);
   bt.lineTo(5, 13.5f);
   bt.lineTo(11.5f, 13.5f);
   bt.lineTo(10.5f, 21.5f);
   bt.lineTo(19, 10.5f);
   bt.lineTo(12.5f, 10.5f);
   bt.close();
   c.drawPath(bt, p);
  } else if (kind == INFO) {
   c.drawCircle(12, 12, 9, p);
   c.drawLine(12, 11, 12, 16.5f, p);
   c.drawPoint(12, 7.5f, p);
  } else if (kind == EXT) {
   c.drawLine(10, 14, 19, 5, p);
   c.drawLine(13, 5, 19, 5, p);
   c.drawLine(19, 5, 19, 11, p);
   c.drawLine(18, 14, 18, 19, p);
   c.drawLine(18, 19, 5, 19, p);
   c.drawLine(5, 19, 5, 6, p);
   c.drawLine(5, 6, 10, 6, p);
  } else if (kind == TRASH) {
   c.drawLine(4, 6.5f, 20, 6.5f, p);
   c.drawLine(9, 6.5f, 9, 4, p);
   c.drawLine(9, 4, 15, 4, p);
   c.drawLine(15, 4, 15, 6.5f, p);
   c.drawRoundRect(6, 6.5f, 18, 20.5f, 2, 2, p);
   c.drawLine(10, 10.5f, 10, 16.5f, p);
   c.drawLine(14, 10.5f, 14, 16.5f, p);
  } else if (kind == EDIT) {
   c.drawLine(4, 20, 8.5f, 19, p);
   c.drawLine(8.5f, 19, 19.5f, 8, p);
   c.drawLine(19.5f, 8, 16, 4.5f, p);
   c.drawLine(16, 4.5f, 5, 15.5f, p);
   c.drawLine(5, 15.5f, 4, 20, p);
  } else if (kind == TYPE) {
   c.drawLine(4.5f, 6, 19.5f, 6, p);
   c.drawLine(12, 6, 12, 19, p);
   c.drawLine(8.5f, 19, 15.5f, 19, p);
  } else if (kind == LOCK) {
   c.drawRoundRect(5, 10.5f, 19, 20.5f, 2.5f, 2.5f, p);
   c.drawArc(8, 3.5f, 16, 14, 180, 180, false, p);
  } else {
   for (int i = 0; i < 3; i++) {
    float y = 5.5f + 6.5f * i;
    float x = i == 1 ? 15.5f : 8.5f;
    c.drawLine(3.5f, y, x - 2.2f, y, p);
    c.drawCircle(x, y, 2.1f, p);
    c.drawLine(x + 2.2f, y, 20.5f, y, p);
   }
  }
  c.restore();
 }

 public int getIntrinsicWidth() { return size; }
 public int getIntrinsicHeight() { return size; }
 public void setAlpha(int a) { p.setAlpha(a); }
 public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
 public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
