package org.bbs1.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.FileNotFoundException;

/** 仅通过临时 URI 授权向系统安装器提供更新 APK，不暴露其他私有文件。 */
public class UpdateApkProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    private void check(Uri uri) throws FileNotFoundException {
        if (!"/app-update.apk".equals(uri.getPath()) || uri.getQuery() != null
                || !AppUpdate.apk(getContext()).isFile()) throw new FileNotFoundException("APK 不存在");
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        check(uri);
        if (!"r".equals(mode)) throw new FileNotFoundException("只允许读取 APK");
        return ParcelFileDescriptor.open(AppUpdate.apk(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) { return "application/vnd.android.package-archive"; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        try { check(uri); } catch (FileNotFoundException error) { return null; }
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) values[i] = "bbs1-update.apk";
            if (OpenableColumns.SIZE.equals(columns[i])) values[i] = AppUpdate.apk(getContext()).length();
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
}
