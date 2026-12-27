<div align="center">

# ⚡ Hundred One

**Быстрый, лёгкий и максимально кастомизируемый Android-клиент для Xray-core и sing-box.**

[![Release](https://img.shields.io/github/v/release/HundredLTD/HundredOne?style=for-the-badge&color=00E676&label=Release)](https://github.com/HundredLTD/HundredOne/releases/latest)
[![Android](https://img.shields.io/badge/Android-9.0%2B%20(ARM64)-0A231B?style=for-the-badge&logo=android&logoColor=00FF88)](https://github.com/HundredLTD/HundredOne/releases/latest)
[![Xray](https://img.shields.io/badge/Xray--core-v26.12.22-0A231B?style=for-the-badge)](https://github.com/XTLS/Xray-core)
[![sing-box](https://img.shields.io/badge/sing--box-v1.14.11-0A231B?style=for-the-badge)](https://github.com/SagerNet/sing-box)

<br>

### ⬇️ [Скачать последнюю версию APK (GitHub Releases)](https://github.com/HundredLTD/HundredOne/releases/latest)

<sub>Прямая ссылка на v1.0.0: <a href="https://github.com/HundredLTD/HundredOne/releases/download/v1.0.0/HundredOne-1.0.0.apk">HundredOne-1.0.0.apk</a> · Вес ~40 МБ · Без рекламы и трекеров</sub>

<br>

[Возможности](#-возможности) · [Быстрый старт](#-быстрый-старт) · [Безопасность](#-безопасность-и-разрешения) · [URL-схемы](#-url-схемы) · [Сборка](#-сборка-из-исходников)

</div>

---

## ✨ Возможности

| Категория | Что внутри |
| :--- | :--- |
| **Ядра и протоколы** | **Xray-core** (`VLESS Reality`, `XHTTP`, `VMess`, `Trojan`, `Shadowsocks`, `Hysteria2`, группы балансировщиков) и **sing-box** (`TCP / WS / gRPC / HTTPUpgrade`) |
| **Режимы работы** | Системный VPN (`TUN`) и локальный прокси (`SOCKS5 127.0.0.1:10808` / `HTTP 127.0.0.1:10809`, опционально LAN) |
| **Переключение без разрыва** | Бесшовная смена локаций прямо при включённом VPN без утечки трафика |
| **Способы подключения** | Одноразовый 5-минутный код, сканер QR камерой (`Camera2` + ZXing), QR из галереи, `https://` подписки (Xray JSON / Base64) и прямые ссылки (`vless://`, `hy2://`, `trojan://`, `vmess://`, `ss://`, `socks://`) |
| **Удобство** | Параллельный замер пинга, поиск серверов и **приложений без VPN**, индивидуальные настройки каждой подписки (`HWID`, `User-Agent`, сортировка, таймаут, автообновление) |
| **Для продвинутых** | Фрагментация (DPI), `Mux`, выбор `IPv4/IPv6`, `DNS`, `MTU`, встроенные логи с маскировкой ключей и UUID |
| **Кастомизация** | Полная `RGBA / HEX` палитра с прозрачностью, переливающиеся градиенты, **4 стиля кнопки** (*Орбита / Аврора / Радар / Минимал*), пресеты фонов + своё фото, загрузка шрифтов `.ttf / .otf`, настройка анимаций |
| **Автообновление** | Проверка и установка новых версий прямо из приложения через GitHub Releases |

---

## 🚀 Быстрый старт

1. **[Скачай APK](https://github.com/HundredLTD/HundredOne/releases/latest)** и установи на телефон (**Android 9.0+**, `arm64-v8a`).
2. Нажми **`+`** (или **«Ввести код»**) и добавь профиль:
   - по одноразовому **5-минутному коду** из бота/кабинета,
   - через **QR-код** камерой или из галереи,
   - по любой **ссылке подписки** (`https://...`) или прямой ссылке сервера (`vless://...`).
3. Нажми большую кнопку **«Подключить»** — готово!

> **Совет:** если какие-то банки или локальные приложения не открываются при включённом VPN, добавь их в **Настройки → Приложения без VPN** (там есть быстрый поиск).

---

## 🛡 Безопасность и разрешения

Весь исходный код клиента открыт — любой может проверить каждую строчку и собрать точно такой же APK самостоятельно.

- **`INTERNET`** — подключение к серверам и загрузка подписок (только HTTPS, `usesCleartextTraffic="false"`).
- **`CAMERA`** — запрашивается только при нажатии на сканер QR-кода.
- **`POST_NOTIFICATIONS`** — отображение статуса и скорости VPN в шторке уведомлений.
- **`REQUEST_INSTALL_PACKAGES`** — запуск установщика при нажатии кнопки «Обновить».
- **`allowBackup="false"`** — подписки, конфиги и `HWID` не улетают в облачные бэкапы.
- **Проверка целостности:** `build.sh` сверяет `SHA-256` всех скачиваемых компонентов (`libv2ray.aar`, `sing-box`, `geoip.dat`, `geosite.dat`, `zxing.jar`).
- **Секреты в логах:** UUID, ключи Reality, пароли и токены автоматически маскируются при копировании логов и конфига.

---

## 🔗 URL-схемы

Поддерживается управление приложением и быстрый импорт по ссылкам `hundredone://` (все операции импорта требуют подтверждения внутри приложения):

| Схема | Действие |
| :--- | :--- |
| `hundredone://connect` | Запустить VPN |
| `hundredone://disconnect` | Остановить VPN |
| `hundredone://toggle` | Переключить состояние VPN |
| `hundredone://code/XXXXX-XXXXX` | Активировать 5-минутный код |
| `hundredone://add/https://...` | Импортировать подписку или ссылку сервера |

---

## 🔨 Сборка из исходников

Требования: **JDK 21**, **Android SDK** (`platforms;android-35`, `build-tools;35.0.0`), `curl`, `unzip`, `zip`.

    export ANDROID_HOME="$HOME/Android/Sdk"
    ARM64_ONLY=1 ./build.sh

Для подписи своим постоянным релизным ключом:

    export HUNDRED_KS="/path/to/release.jks"
    export HUNDRED_KS_PASS="..."
    export HUNDRED_KEY_ALIAS="hundredone"
    export HUNDRED_KEY_PASS="..."
    ARM64_ONLY=1 ./build.sh

Готовый файл появится в `build/HundredOne.apk`.

---

## 💻 Версия для ПК

Клиент для **Windows (`.exe`)** и **Linux (`.AppImage` / `.deb`)** — *в разработке*.

---

<div align="center">

<sub>Ядро <b>Xray-core</b> распространяется под лицензией MPL-2.0 · <b>sing-box</b> — под лицензией GPL-3.0 (текст лицензии включается в <code>assets/sing-box-LICENSE.txt</code> при сборке).</sub>

</div>
