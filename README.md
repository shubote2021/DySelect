# DySelect

抖音「查看视频文稿」页面一键复制全文的 LSPosed 模块。

## 背景

抖音的文稿正文用的是自定义控件
`com.ss.android.ugc.aweme.feed.visual_speech.ui.widget.VisualSpeechTextView`。
这个 View 自己吞掉了长按手势，不交给系统的文本选择逻辑，
所以无论怎么长按都不会出现「全选 / 复制」菜单，
即使把 `textIsSelectable` 设为 `true` 也一样。

## 做法

在目标进程里 hook `TextView.setText` 的两个重载，命中长度 ≥ 200 字的文本后：

1. 把该 TextView 设为可选（`setTextIsSelectable(true)` 等，保留手动选择的可能性）
2. 直接把全文写入系统剪贴板，并弹一条 Toast 提示字数

同一个 TextView 只复制一次，用 `WeakHashMap` 去重，避免滚动时反复覆盖剪贴板。
200 字的长度门槛用于过滤标题、评论等短文本，不污染用户原有剪贴板内容。

## 实测

```
[DySelect] copied len=3921 cls=...VisualSpeechTextView
```

3921 字的文稿一次抓全，无截断。

## 构建

依赖（Debian/Ubuntu）：

```
apt-get install -y openjdk-25-jdk-headless aapt apksigner zipalign unzip zip
```

另需放到 `libs/` 下（未随仓库提交）：

| 文件 | 用途 | 来源 |
|---|---|---|
| `android.jar` | 编译用 Android 存根 | `com.google.android:android:4.1.1.4` |
| `api-82.jar` | Xposed API 82 | `de.robv.android.xposed:api:82` |
| `r8.jar` | 内含 d8，class → dex | `com.android.tools:r8` |

```
bash build.sh
```

产物：`DySelect.apk`（约 12.7 KB，v1 签名）。

`build.sh` 五步：javac → d8 → aapt package → 合并 dex 并 zipalign → apksigner 签名。

## 安装

```
pm install -r DySelect.apk
```

然后在 LSPosed 里启用模块，作用域勾选「抖音」。

命令行方式（root）：

```
sqlite3 /data/adb/lspd/config/modules_config.db \
  "INSERT OR REPLACE INTO modules_state(module_pkg_name,user_id,enabled,scope_request_blocked) VALUES('com.eta.dyselect',0,1,0);"
sqlite3 /data/adb/lspd/config/modules_config.db \
  "INSERT OR REPLACE INTO scope(module_pkg_name,app_pkg_name,user_id) VALUES('com.eta.dyselect','com.ss.android.ugc.aweme',0);"
```

改完直接重启设备，让 lspd 与 system_server 重建连接。
不要 kill lspd，会导致 system_server 崩溃触发软重启。

## 使用

打开任意带语音的视频 → 长按 → 上滑菜单 → 查看视频文稿。
进入页面会自动复制，底部弹 Toast 显示「文稿已复制 N 字」，随后到任意输入框粘贴即可。

## 限制

- 自动复制要求抖音处于前台，这是 Android 10 起对后台读写剪贴板的系统限制
- 只对长度 ≥ 200 字的文本生效
- 若目标页面不走 `TextView.setText`（例如 WebView 渲染），需要换 hook 点
