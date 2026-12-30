package work.hund.one;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;

/** Блокировка входа системным PIN / отпечатком (не затрагивает работающий VPN) */
final class AppLock {
 static boolean isDeviceSecure(Context ctx) {
  KeyguardManager km = ctx.getSystemService(KeyguardManager.class);
  return km != null && km.isDeviceSecure();
 }

 @SuppressWarnings("deprecation")
 static boolean prompt(Activity act, int reqCode) {
  KeyguardManager km = act.getSystemService(KeyguardManager.class);
  if (km == null || !km.isDeviceSecure()) return false;
  Intent i = km.createConfirmDeviceCredentialIntent("Hundred One", "Подтверди вход в приложение");
  if (i == null) return false;
  act.startActivityForResult(i, reqCode);
  return true;
 }
}
