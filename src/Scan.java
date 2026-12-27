package work.hund.one;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
final class Scan {
 static String read(int w,int h,int[] pixels)throws Exception{
  LuminanceSource source=new RGBLuminanceSource(w,h,pixels);
  try{return decode(source);}catch(ReaderException e){return decode(source.invert());}
 }
 private static String decode(LuminanceSource source)throws ReaderException{
  return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText().trim();
 }
}
