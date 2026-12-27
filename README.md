# Hundred One

Нативный Android-клиент (Java, Android 9.0+ / API 28) для работы с **Xray-core v26.12.22** и **sing-box v1.14.11**.

## Возможности
- **Ядра:** Xray-core (`VLESS Reality`, `XHTTP`, `VMess`, `Trojan`, `Shadowsocks`, `Hysteria2`, группы автовыбора) и `sing-box`
- **Режимы:** системный VPN (`TUN`) и локальный прокси (`SOCKS5 127.0.0.1:10808` / `HTTP 127.0.0.1:10809`)
- **Бесшовное переключение** локаций без разрыва VPN-интерфейса
- **Импорт:** 5-минутный код, сканер QR камерой (`Camera2` + ZXing), QR из галереи, `https://` подписки (Xray JSON / Base64), прямые ссылки (`vless://`, `hy2://`, `trojan://`, `vmess://`, `ss://`, `socks://`)
- **Удобство:** параллельный пинг, поиск серверов и приложений без VPN, настройки каждой подписки (`HWID`, `User-Agent`, сортировка, таймаут), расширенные настройки туннеля (`Fragment`, `Mux`, `IPv4/IPv6`, `DNS`, `MTU`), логи (с маскировкой ключей и UUID)
- **Кастомизация:** полная `RGBA / HEX` палитра, переливающиеся градиенты, 4 стиля кнопки, фоны и своё фото, загрузка шрифтов `.ttf/.otf`, анимации
- **Автообновление** через GitHub Releases

## Безопасность и разрешения
- `INTERNET` — подключение к серверам и обновление подписок (строго HTTPS, `usesCleartextTraffic="false"`).
- `CAMERA` — только по запросу для сканирования QR-кода.
- `POST_NOTIFICATIONS` — показ активного VPN-статуса и скорости в уведомлениях.
- `REQUEST_INSTALL_PACKAGES` — установка обновлений APK при нажатии «Обновить».
- `allowBackup="false"` — подписки и HWID не выгружаются в облачные бэкапы.
- В `build.sh` все скачиваемые зависимости проверяются по **SHA-256**.

## Сборка из исходников
Требуются: JDK 21, Android SDK (`platforms;android-35`, `build-tools;35.0.0`), `curl`, `unzip`, `zip`.

    export ANDROID_HOME="$HOME/Android/Sdk"
    ARM64_ONLY=1 ./build.sh

Для релизной подписи своим ключом:

    export HUNDRED_KS="/path/to/release.jks"
    export HUNDRED_KS_PASS="..."
    export HUNDRED_KEY_ALIAS="hundredone"
    export HUNDRED_KEY_PASS="..."
    ARM64_ONLY=1 ./build.sh

> Примечание: `sing-box` распространяется под лицензией GPL-3.0; файл лицензии автоматически включается в `assets/sing-box-LICENSE.txt` при сборке.
