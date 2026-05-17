package com.example.txtchaptersplitter;

import android.app.AlertDialog;
import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int REQUEST_OPEN_TXT = 1001;
    private static final int REQUEST_CREATE_TXT = 1002;

    private Uri sourceUri;
    private TextView fileView;
    private EditText startInput;
    private EditText endInput;
    private TextView resultView;
    private ProgressDialog progressDialog;
    private ChapterExtractor.Result lastResult;
    private int lastStart;
    private int lastEnd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("TXT章节拆分");
        setContentView(createContentView());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();
        if (requestCode == REQUEST_OPEN_TXT) {
            sourceUri = uri;
            int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
            if (flags != 0) {
                getContentResolver().takePersistableUriPermission(uri, flags);
            }
            fileView.setText(getDisplayName(uri));
            resultView.setText("");
            lastResult = null;
        } else if (requestCode == REQUEST_CREATE_TXT) {
            writeSelectedRange(uri);
        }
    }

    private View createContentView() {
        int pad = dp(18);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = text("TXT章节拆分", 24, true);
        root.addView(title, matchWrap());

        fileView = text("未选择TXT文件", 15, false);
        fileView.setPadding(0, dp(18), 0, dp(8));
        root.addView(fileView, matchWrap());

        Button chooseButton = new Button(this);
        chooseButton.setText("选择TXT文件");
        chooseButton.setOnClickListener(v -> openTxtFile());
        root.addView(chooseButton, matchWrap());

        startInput = numberInput("起始章节，例如 400");
        endInput = numberInput("结束章节，例如 800");
        root.addView(startInput, matchWrap());
        root.addView(endInput, matchWrap());

        Button countButton = new Button(this);
        countButton.setText("统计字数");
        countButton.setOnClickListener(v -> countSelectedRange());
        root.addView(countButton, matchWrap());

        Button saveButton = new Button(this);
        saveButton.setText("确认并导出TXT");
        saveButton.setOnClickListener(v -> confirmAndSave());
        root.addView(saveButton, matchWrap());

        resultView = text("", 15, false);
        resultView.setPadding(0, dp(16), 0, 0);
        root.addView(resultView, matchWrap());

        return root;
    }

    private void openTxtFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_OPEN_TXT);
    }

    private void countSelectedRange() {
        Range range = readRangeOrShowError();
        if (range == null || sourceUri == null) {
            if (sourceUri == null) {
                toast("请先选择TXT文件");
            }
            return;
        }

        showProgress("正在统计字数...");
        new Thread(() -> {
            try (BufferedReader reader = openReader(sourceUri)) {
                ChapterExtractor.Result result = ChapterExtractor.countRange(reader, range.start, range.end);
                runOnUiThread(() -> {
                    hideProgress();
                    lastResult = result;
                    lastStart = range.start;
                    lastEnd = range.end;
                    resultView.setText(formatResult(result, range.start, range.end));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    hideProgress();
                    showError(e);
                });
            }
        }).start();
    }

    private void confirmAndSave() {
        Range range = readRangeOrShowError();
        if (range == null || sourceUri == null) {
            if (sourceUri == null) {
                toast("请先选择TXT文件");
            }
            return;
        }
        if (lastResult == null || lastStart != range.start || lastEnd != range.end) {
            toast("请先统计当前章节范围的字数");
            return;
        }
        if (!lastResult.hasContent()) {
            toast("没有匹配到可导出的内容");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("确认导出")
                .setMessage(formatResult(lastResult, range.start, range.end))
                .setNegativeButton("取消", null)
                .setPositiveButton("导出", (dialog, which) -> {
                    String filename = "chapters_" + range.start + "_" + range.end + ".txt";
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("text/plain");
                    intent.putExtra(Intent.EXTRA_TITLE, filename);
                    startActivityForResult(intent, REQUEST_CREATE_TXT);
                })
                .show();
    }

    private void writeSelectedRange(Uri outputUri) {
        showProgress("正在导出TXT...");
        new Thread(() -> {
            try (
                    BufferedReader reader = openReader(sourceUri);
                    OutputStream outputStream = openOutputStream(outputUri);
                    BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))
            ) {
                ChapterExtractor.writeRange(reader, lastStart, lastEnd, writer);
                runOnUiThread(() -> {
                    hideProgress();
                    toast("导出完成");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    hideProgress();
                    showError(e);
                });
            }
        }).start();
    }

    private BufferedReader openReader(Uri uri) throws Exception {
        InputStream inputStream = getContentResolver().openInputStream(uri);
        if (inputStream == null) {
            throw new IllegalStateException("无法打开文件");
        }
        return new BufferedReader(new InputStreamReader(inputStream, detectCharset(uri)), 64 * 1024);
    }

    private OutputStream openOutputStream(Uri uri) throws Exception {
        OutputStream outputStream = getContentResolver().openOutputStream(uri);
        if (outputStream == null) {
            throw new IOException("无法创建导出文件");
        }
        return outputStream;
    }

    private Charset detectCharset(Uri uri) {
        String name = getDisplayName(uri).toLowerCase();
        if (name.endsWith(".gbk") || name.endsWith(".gb2312")) {
            return Charset.forName("GBK");
        }
        return StandardCharsets.UTF_8;
    }

    private String formatResult(ChapterExtractor.Result result, int start, int end) {
        if (result.matchedChapterCount == 0) {
            return "未匹配到第" + start + "章到第" + end + "章。请检查章节标题格式。";
        }
        return "匹配章节：" + result.firstMatchedChapter + " - " + result.lastMatchedChapter
                + "\n章节标题数：" + result.matchedChapterCount
                + "\n正文行数：" + result.lineCount
                + "\n非空白字数：" + result.charCount;
    }

    private Range readRangeOrShowError() {
        try {
            int start = Integer.parseInt(startInput.getText().toString().trim());
            int end = Integer.parseInt(endInput.getText().toString().trim());
            if (start <= 0 || end <= 0 || start > end) {
                toast("请输入有效章节范围");
                return null;
            }
            return new Range(start, end);
        } catch (NumberFormatException e) {
            toast("章节必须是数字");
            return null;
        }
    }

    private String getDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
        }
        return uri.getLastPathSegment() == null ? "已选择文件" : uri.getLastPathSegment();
    }

    private EditText numberInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setPadding(0, dp(12), 0, dp(12));
        return input;
    }

    private TextView text(String value, int sp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        if (bold) {
            view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        }
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, dp(6), 0, dp(6));
        return params;
    }

    private void showProgress(String message) {
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(message);
        progressDialog.setCancelable(false);
        progressDialog.show();
    }

    private void hideProgress() {
        if (progressDialog != null) {
            progressDialog.dismiss();
            progressDialog = null;
        }
    }

    private void showError(Exception e) {
        new AlertDialog.Builder(this)
                .setTitle("处理失败")
                .setMessage(e.getMessage() == null ? e.toString() : e.getMessage())
                .setPositiveButton("确定", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Range {
        final int start;
        final int end;

        Range(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }
}
