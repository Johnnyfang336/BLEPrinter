package com.bleprint.printer.native_app.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;

import com.dantsu.escposprinter.EscPosPrinter;
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection;
import com.dantsu.escposprinter.exceptions.EscPosConnectionException;
import com.dantsu.escposprinter.exceptions.EscPosEncodingException;
import com.dantsu.escposprinter.exceptions.EscPosParserException;
import com.dantsu.escposprinter.exceptions.EscPosBarcodeException;
import com.bleprint.printer.native_app.R;
import com.bleprint.printer.native_app.utils.BitmapPrinterHelper;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class PrinterHelper {

    private static final Executor executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface PrintCallback {
        void onSuccess();
        void onError(String error);
    }

    public static void printFormattedText(Context context, String formattedText, PrintCallback callback) {
        executor.execute(() -> {
            try {
                BluetoothConnection connection = BluetoothManager.getCurrentPrinter();
                if (connection == null) {
                    mainHandler.post(() -> callback.onError(context.getString(R.string.error_printer_not_connected)));
                    return;
                }

                EscPosPrinter printer = new EscPosPrinter(connection, 203, 48f, 32);
                BitmapPrinterHelper.printFormattedTextAndCutWithDensity(printer, formattedText, context);

                mainHandler.post(callback::onSuccess);
            } catch (EscPosConnectionException | EscPosParserException | EscPosEncodingException | EscPosBarcodeException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static String buildTextPrintCommand(String text, String alignment) {
        String alignTag;
        switch (alignment) {
            case "center":
                alignTag = "[C]";
                break;
            case "right":
                alignTag = "[R]";
                break;
            default:
                alignTag = "[L]";
                break;
        }
        return alignTag + text + "\n";
    }

    public static String buildBarcodePrintCommand(String type, String value) {
        StringBuilder sb = new StringBuilder();
        if ("qr".equalsIgnoreCase(type)) {
            sb.append("[C]<qrcode size='20'>").append(value).append("</qrcode>\n");
        } else if ("code128".equalsIgnoreCase(type)) {
            sb.append("[C]<barcode type='128' height='10'>").append(value).append("</barcode>\n");
        }
        return sb.toString();
    }

    public static String buildLabelPrintCommand(String title, String subtitle, String price) {
        StringBuilder sb = new StringBuilder();
        sb.append("[C]<u><font size='big'>").append(title).append("</font></u>\n");
        sb.append("[C]").append(subtitle).append("\n");
        sb.append("[C]--------------------------------\n");
        sb.append("[R]Price: [R]").append(price).append("\n");
        sb.append("[L]\n");
        return sb.toString();
    }

    /**
     * 构建简化的标签打印命令
     * @param content 标签内容（支持多行）
     * @param width 标签宽度(mm)
     * @param height 标签高度(mm)
     * @return 格式化的打印命令
     */
    public static String buildSimpleLabelPrintCommand(String content, int width, int height) {
        StringBuilder sb = new StringBuilder();
        
        // 添加标签尺寸信息作为注释（实际不打印）
        sb.append("[L]\n");
        sb.append("[C]").append("Label: ").append(width).append("x").append(height).append("mm\n");
        sb.append("[C]--------------------------------\n");
        
        // 处理多行内容
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                sb.append("[C]").append(line.trim()).append("\n");
            }
        }
        
        sb.append("[C]--------------------------------\n");
        sb.append("[L]\n");
        
        return sb.toString();
    }
}


