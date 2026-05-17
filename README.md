# TXT章节拆分 Android App

一个本地 Android 应用，用来选择一本 TXT 小说，按章节范围统计字数并导出指定章节内容。

## 功能

- 选择本机 TXT 文件
- 输入起始章节和结束章节，例如 `400`、`800`
- 匹配 `第400章`、`第 400 章`、`第四百章`、`第八百章` 等章节标题
- 先统计匹配章节、行数、非空白字数
- 用户确认后导出新的 TXT 文件

## GitHub 云端打包

本项目不需要在本机打包。推送到 GitHub 后，可以用 Actions 云端构建：

1. 打开仓库的 `Actions`
2. 选择 `Android Release`
3. 点击 `Run workflow`
4. 构建完成后在 artifact 下载 APK

如果要自动发布 Release：

```bash
git tag v1.0.0
git push origin v1.0.0
```

GitHub Actions 会构建 release APK，并把 APK 上传到对应 GitHub Release。
