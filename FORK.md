# ZeldaWWHDRecompAndroid Fork 维护指南

本仓库是基于 [GreenNaugahyde/ZeldaWWHDRecompAndroid](https://github.com/GreenNaugahyde/ZeldaWWHDRecompAndroid)（原版 macOS 项目为 [ZeldaWWHDRecomp/ZeldaWWHDRecomp](https://github.com/ZeldaWWHDRecomp/ZeldaWWHDRecomp)）维护的个人定制 Fork，当前基线已同步至上游 **Version 0.9.9g**。

## 本 Fork 相对上游的定制改动

所有改动按功能拆分为独立的原子提交，便于日后 `rebase` 跟进上游更新：

1. **构建与 NDK 兼容 (`fix(build)`)**
   - `android/app/build.gradle`：`ndkVersion` 支持 `-PwwhdNdkVersion=<version>` 覆盖（默认 `29.0.14206865`）。
   - 修复非 `WWHD_DEVICE_RECOMP`（PC 端 `recomp.py` 预编译模式）下的 C++ 头文件与链接符号问题（`CMakeLists.txt`、`runtime/src/android/jni_main.cpp`、`runtime/src/mods/loot_sword.cpp`）。
2. **统一机身共享存储目录 (`feat(android)`)**
   - 新增 `GameStorage.java` 与 `MANAGE_EXTERNAL_STORAGE` 权限引导。
   - 授权「所有文件访问权限」后，游戏数据、正式存档、即时存档、Mod 与日志统一存放在 `/sdcard/Games/ZeldaWWHD/`（卸载重装 APK 数据不丢失），并支持自动扫描 `/sdcard/Games/*` 下带有 `titleid.txt` 或 `code/cking.rpx` 的目录：
     - 游戏文件：`/sdcard/Games/ZeldaWWHD/game/`（或平铺在根目录）
     - 正式存档：`/sdcard/Games/ZeldaWWHD/save/`
     - 即时存档 / 分页：`/sdcard/Games/ZeldaWWHD/states/`、`save-pages/`
     - 随机化器 / Mod / 日志：`rando/`、`packs/`、`captures/`、`wwhd.env`
   - 编译产物 `codecache/`、`shadercache/`、`gpu_drivers/` 仍保留在应用私有目录（避免 `/sdcard` 的 `noexec` 限制）。
3. **简体中文菜单与 CJK 渲染修复 (`feat(i18n)`)**
   - 新增完整的 `android/app/src/main/res/values-zh/strings.xml`（与上游 `values/strings.xml` 100% 同步），并在「游戏 › 菜单语言」中加入 `中文`（默认启用）。
   - 修复 `GameUi.GameText` / `SongPanel` / `GameFont`：含 CJK 字符或游戏点阵字库缺失字符的文本自动回退至 Android 原生 `TextView` 渲染与 CJK 换行，避免笔画破碎与文本溢出。

---

## Git Remote 配置与首次推送

当前已将上游仓库分离，避免误推上游：

- `upstream-android` → `https://github.com/GreenNaugahyde/ZeldaWWHDRecompAndroid.git`
- `upstream-core` → `https://github.com/ZeldaWWHDRecomp/ZeldaWWHDRecomp.git`

在 GitHub 上新建/Fork 自己的仓库后，绑定 `origin` 并推送：

```bash
git remote add origin https://github.com/<你的用户名>/ZeldaWWHDRecompAndroid.git
git push -u origin android
```

---

## 长期同步上游版本流程

每当上游 `GreenNaugahyde/ZeldaWWHDRecompAndroid` 发布新版本时：

```bash
# 1. 拉取上游最新提交
git fetch upstream-android

# 2. 将本 Fork 的原子提交变基到上游最新 android 分支
git rebase upstream-android/android
```

同步完成后，检查上游是否新增了未翻译的菜单文本：

```bash
python -c "import xml.etree.ElementTree as ET; s=ET.parse('android/app/src/main/res/values/strings.xml').getroot(); d=ET.parse('android/app/src/main/res/values-zh/strings.xml').getroot(); dk={(e.tag,e.attrib.get('name')) for e in d}; [print(ET.tostring(e, encoding='unicode').strip()) for e in s if (e.tag,e.attrib.get('name')) not in dk]"
```

补齐新增中文条目后，推送到自己的 Fork：

```bash
git push --force-with-lease origin android
```

---

## 本地编译与安装

### 1. 生成重编译 C 代码（仅首次或上游修改 `tools/recomp/` / `hooks*.txt` 后需要）

```bash
python tools/recomp/recomp.py build/cking.rpx build/gen
```

> 注：`build/`、`*.rpx`、游戏文件与密钥均已在 `.gitignore` 中忽略，**切勿提交到公开仓库**。

### 2. 编译 Release APK

```bash
cd android
./gradlew :app:assembleRelease
# 如需指定其他 NDK 版本：
# ./gradlew :app:assembleRelease -PwwhdNdkVersion=27.2.12479018
```

产物路径：`android/app/build/outputs/apk/release/app-release.apk`。

### 3. 安装到设备并授权存储访问

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
adb shell appops set org.wwhdrecomp.app MANAGE_EXTERNAL_STORAGE allow
adb shell am start -n org.wwhdrecomp.app/.MainActivity
```
