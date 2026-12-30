# K5 写频 · 原生版

对讲机（K5 / K6 系列）的安卓写频工具，**纯原生界面**，不套网页。

界面和串口通信全部用 Java 手写 View + 自建协议栈实现，参照 [K5Web](https://k5.vicicode.com)（作者 silenty4ng，MIT）的串口协议与码表结构重写，不是把网页塞进 WebView。

- 包名：`com.k5web.app`
- 最低支持 Android 5.0（API 21），目标 API 33
- 当前版本：2.1.0（versionCode 20100）
- 依赖：`usb-serial-for-android`（PL2303 / CH340 / CP210x / FTDI），无 AndroidX

## 功能

| 分组 | 内容 |
|---|---|
| 信道 | 读取 / 编辑 / 写入、200 条信道表、越界校验、卡片视图、CSV 导入导出、Excel（k5web 模板）导入导出、信道分享码与网页版互通 |
| 开机图 | 读取、编辑、写入，生成分享码 / 导入分享码 |
| 固件 | 整包刷写、CRC 校验、多固件引导 |
| 其它写入 | 字库、设置项、FM 收音机预设、MDC 联系人、DTMF 码本、整片备份与还原 |
| 在线 | 在线工坊（信道包 / 开机图 / 固件，下载即用）、台站坐标、双星过境对比 |
| 参考 | 写作指南（刷机顺序、117P6 扩容、固件家族差异）、文本消息说明页、机型与串口检测 |

支持机型识别按 `Cfg.java` 内的表匹配（UVE / LOSEHU P K / LOSEHU P / LOSEHU D / 默认官方），对应关系见 `src/com/k5web/app/Cfg.java`。

## 构建

需要 JDK 17、Android build-tools（aapt2 / d8 / zipalign / apksigner）、`android.jar`、`usb-serial-for-android` 的 `classes.jar`。

```bash
export JDK=/path/to/jdk17/bin
export BT=/path/to/build-tools/34.0.0
export AJAR=/path/to/platforms/android-35/android.jar
export USBSERIAL=/path/to/usbserial/classes.jar
# 自己生成签名（仓库里不带 keystore）
keytool -genkeypair -keystore k5web.keystore -alias k5web -keyalg RSA -keysize 2048 \
  -validity 10000 -storepass android -keypass android -dname "CN=k5web"
./build.sh          # 产物：dist/k5web-native.apk
```

`build.sh` 是手工链：`aapt2 compile` → `aapt2 link` → `javac` → `d8` → `zip` → `zipalign` → `apksigner`，不依赖 Gradle。

## 目录

```
AndroidManifest.xml
build.sh                 构建脚本
src/com/k5web/app/       全部 Java 源码（单 Activity + 手写 View）
res/                     布局、drawable、字体
assets/                  各固件族字库等随包资源
```

关键文件：

- `Proto.java` / `Serial.java` —— 串口帧、握手、EEPROM 读写、刷机分块
- `Codeplug.java` —— 信道表、扫描位、名字区等地址与编解码
- `Cfg.java` —— 机型识别表
- `Share.java` —— 分享码（与 k5web 服务互通）
- `ChSheet.java` / `Xlsx.java` —— Excel 模板互转
- `Sat.java` —— 卫星轨道、过境、多普勒

## 说明

- 分享码、在线工坊、星历会联网，其余全部本地完成，不收集个人信息。
- 刷机、写字库、写开机图都不可逆，动手前请先做整片备份。
- 协议与码表结构来自 K5Web（MIT）；117P6 扩容资料来自 BH3RVG 火星人；`assets/` 内字库文件来自对应固件包。本项目仅做原生客户端移植。

## 授权

MIT，见 `LICENSE`。上游 K5Web 版权归 silenty4ng。
