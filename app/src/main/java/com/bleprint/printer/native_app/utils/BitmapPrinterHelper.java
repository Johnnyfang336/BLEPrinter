package com.bleprint.printer.native_app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.util.Log;
import android.graphics.Color;

import com.dantsu.escposprinter.EscPosPrinter;
import com.dantsu.escposprinter.EscPosPrinterCommands;
import com.dantsu.escposprinter.connection.DeviceConnection;
import com.dantsu.escposprinter.exceptions.EscPosBarcodeException;
import com.dantsu.escposprinter.exceptions.EscPosConnectionException;
import com.dantsu.escposprinter.exceptions.EscPosEncodingException;
import com.dantsu.escposprinter.exceptions.EscPosParserException;
import com.dantsu.escposprinter.textparser.IPrinterTextParserElement;
import com.dantsu.escposprinter.textparser.PrinterTextParser;
import com.dantsu.escposprinter.textparser.PrinterTextParserColumn;
import com.dantsu.escposprinter.textparser.PrinterTextParserImg;
import com.dantsu.escposprinter.textparser.PrinterTextParserLine;
import com.dantsu.escposprinter.textparser.PrinterTextParserString;
import com.bleprint.printer.native_app.MainActivity;
import com.bleprint.printer.native_app.R;

/**
 * Bitmap 打印辅助类
 * 用于将任何内容转换成 Bitmap 后打印
 */
public class BitmapPrinterHelper {

    public interface PrintCallback {
        void onSuccess();
        void onError(String error);
    }

    private static int getClampedDensityValue(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("PrinterSettings", Context.MODE_PRIVATE);
        int densityValue = MainActivity.getCurrentDensityValue(prefs);
        int clampedDensity = Math.max(1, Math.min(8, densityValue));
        if (clampedDensity != densityValue) {
            Log.w("BitmapPrinter", "打印浓度超出范围，已限制为：" + clampedDensity);
        }
        Log.e("BitmapPrinter", "当前打印浓度：" + clampedDensity);
        return clampedDensity;
    }

    private static float computeGammaFromDensity(int density) {
        float g = 1.0f + (density - 4) * 0.1f;
        if (g < 0.7f) g = 0.7f;
        if (g > 1.4f) g = 1.4f;
        return g;
    }

    public static Bitmap adjustBitmapGammaForDensity(Context context, Bitmap src) {
        int d = getClampedDensityValue(context);
        float gamma = computeGammaFromDensity(d);
        if (Math.abs(gamma - 1.0f) < 0.01f) {
            return src;
        }
        return applyGamma(src, gamma);
    }

    private static Bitmap applyGamma(Bitmap src, float gamma) {
        int w = src.getWidth();
        int h = src.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int[] lut = new int[256];
        for (int i = 0; i < 256; i++) {
            lut[i] = (int) Math.min(255, Math.max(0, Math.round(Math.pow(i / 255.0, gamma) * 255.0)));
        }
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xFF;
            int r = (c >>> 16) & 0xFF;
            int g = (c >>> 8) & 0xFF;
            int b = c & 0xFF;
            r = lut[r];
            g = lut[g];
            b = lut[b];
            px[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    private static EscPosPrinterCommands getPrinterCommands(EscPosPrinter printer) throws NoSuchFieldException, IllegalAccessException {
        if (printer == null) {
            return null;
        }
        java.lang.reflect.Field printerField = EscPosPrinter.class.getDeclaredField("printer");
        printerField.setAccessible(true);
        return (EscPosPrinterCommands) printerField.get(printer);
    }

    private static void writeDensityCommand(EscPosPrinterCommands printerCommands, int clampedDensity) throws NoSuchFieldException, IllegalAccessException {
        if (printerCommands == null) {
            return;
        }
        byte[] densityCmd = new byte[]{
            0x1B, 0x37,
            (byte) (50 + clampedDensity * 10),
            (byte) 100,
            (byte) clampedDensity
        };
        java.lang.reflect.Field connectionField = EscPosPrinterCommands.class.getDeclaredField("printerConnection");
        connectionField.setAccessible(true);
        DeviceConnection connection = (DeviceConnection) connectionField.get(printerCommands);
        if (connection != null) {
            connection.write(densityCmd);
            Log.d("BitmapPrinter", "浓度命令写入缓冲区：" + clampedDensity);
        } else {
            Log.w("BitmapPrinter", "无法获取到 DeviceConnection，浓度命令未写入");
        }
    }

    /**
     * 打印 Bitmap
     * @param context 上下文
     * @param bitmap 要打印的 Bitmap
     * @param callback 打印回调
     */
    public static void printBitmap(Context context, Bitmap bitmap, PrintCallback callback) {
        printBitmap(context, bitmap, "C", callback);
    }

    public static void printBitmap(Context context, Bitmap bitmap, String alignment, PrintCallback callback) {
        if (bitmap == null) {
            callback.onError(context.getString(R.string.error_bitmap_empty));
            return;
        }

        if (!BluetoothManager.isConnected()) {
            callback.onError(context.getString(R.string.error_printer_not_connected));
            return;
        }

        printBitmap(context, bitmap, alignment, false, callback);
    }

    public static void printBitmap(Context context, Bitmap bitmap, String alignment, boolean gradient, PrintCallback callback) {
        if (bitmap == null) {
            callback.onError(context.getString(R.string.error_bitmap_empty));
            return;
        }

        if (!BluetoothManager.isConnected()) {
            callback.onError(context.getString(R.string.error_printer_not_connected));
            return;
        }

        final String alignTag = alignment == null ? "C" : alignment.toUpperCase();

        new Thread(() -> {
            try {
                Log.e("BitmapPrinter", "========== 开始打印 Bitmap ==========");
                Log.e("BitmapPrinter", "Bitmap 尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
                
                int clampedDensity = getClampedDensityValue(context);
                
                EscPosPrinter printer = new EscPosPrinter(
                    BluetoothManager.getCurrentPrinter(), 
                    203,
                    48f,
                    32
                );
                
                Log.e("BitmapPrinter", "打印机对象创建成功");
                Log.e("BitmapPrinter", "打印机宽度（像素）：" + printer.getPrinterWidthPx());
                Log.e("BitmapPrinter", "Bitmap 尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
                float gamma = computeGammaFromDensity(clampedDensity);
                Bitmap gammaBitmap = Math.abs(gamma - 1.0f) < 0.01f ? bitmap : applyGamma(bitmap, gamma);
                
                final int MAX_SEGMENT_HEIGHT = 256;
                int bitmapWidth = gammaBitmap.getWidth();
                int bitmapHeight = gammaBitmap.getHeight();
                
                if (bitmapHeight <= MAX_SEGMENT_HEIGHT) {
                    String hexImage = PrinterTextParserImg.bitmapToHexadecimalString(printer, gammaBitmap, gradient);
                    String formattedText = "[" + alignTag + "]<img>" + hexImage + "</img>\n";
                    printFormattedTextAndCutWithDensity(printer, formattedText, context);
                } else {
                    int segmentCount = (int) Math.ceil((double) bitmapHeight / MAX_SEGMENT_HEIGHT);
                    StringBuilder allSegments = new StringBuilder();
                    for (int i = 0; i < segmentCount; i++) {
                        int startY = i * MAX_SEGMENT_HEIGHT;
                        int segmentHeight = Math.min(MAX_SEGMENT_HEIGHT, bitmapHeight - startY);
                        Bitmap segment = Bitmap.createBitmap(gammaBitmap, 0, startY, bitmapWidth, segmentHeight);
                        String hexImage = PrinterTextParserImg.bitmapToHexadecimalString(printer, segment, gradient);
                        allSegments.append("[").append(alignTag).append("]<img>").append(hexImage).append("</img>\n");
                        if (segment != gammaBitmap) {
                            segment.recycle();
                        }
                    }
                    printFormattedTextAndCutWithDensity(printer, allSegments.toString(), context);
                }
                
                callback.onSuccess();
                
            } catch (Exception e) {
                e.printStackTrace();
                callback.onError(e.getMessage());
            }
        }).start();
    }

    public static void printFormattedTextAndCutWithDensity(EscPosPrinter printer, String formattedText, Context context)
            throws EscPosConnectionException, EscPosParserException, EscPosEncodingException, EscPosBarcodeException {
        if (printer == null) {
            return;
        }

        EscPosPrinterCommands printerCommands;
        try {
            printerCommands = getPrinterCommands(printer);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            Log.e("BitmapPrinter", "无法通过反射获取打印机命令对象，回退默认打印", e);
            printer.printFormattedTextAndCut(formattedText);
            return;
        }
        if (printerCommands == null) {
            Log.w("BitmapPrinter", "无法获取打印机命令对象，回退到默认打印");
            printer.printFormattedTextAndCut(formattedText);
            return;
        }

        int clampedDensity = getClampedDensityValue(context);
        Log.d("BitmapPrinter", "准备写入浓度命令，值：" + clampedDensity);

        printerCommands.reset();
        try {
            writeDensityCommand(printerCommands, clampedDensity);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            Log.e("BitmapPrinter", "写入浓度命令失败，继续使用默认打印流程", e);
            printer.printFormattedTextAndCut(formattedText);
            return;
        }

        PrinterTextParser textParser = new PrinterTextParser(printer);
        PrinterTextParserLine[] linesParsed = textParser.setFormattedText(formattedText).parse();

        for (PrinterTextParserLine line : linesParsed) {
            PrinterTextParserColumn[] columns = line.getColumns();

            IPrinterTextParserElement lastElement = null;
            for (PrinterTextParserColumn column : columns) {
                IPrinterTextParserElement[] elements = column.getElements();
                for (IPrinterTextParserElement element : elements) {
                    element.print(printerCommands);
                    lastElement = element;
                }
            }

            if (lastElement instanceof PrinterTextParserString) {
                printerCommands.newLine();
            }
        }

        printerCommands.feedPaper(printer.mmToPx(20f));
        printerCommands.cutPaper();
        Log.d("BitmapPrinter", "打印完成并切纸");
    }

    /**
     * 打印文本（将文本转换成 Bitmap 后打印）
     * @param context 上下文
     * @param text 文本内容
     * @param alignment 对齐方式：left, center, right
     * @param callback 打印回调
     */
    public static void printText(Context context, String text, String alignment, PrintCallback callback) {
        Log.e("BitmapPrinter", "========== 文本转 Bitmap ==========");
        Log.e("BitmapPrinter", "文本内容：" + text);
        Log.e("BitmapPrinter", "对齐方式：" + alignment);
        
        try {
            // 将文本转换成 Bitmap
            Bitmap bitmap = BitmapConverter.textToBitmap(text, alignment);
            Log.e("BitmapPrinter", "文本转 Bitmap 成功，尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
            
            // 打印 Bitmap
            printBitmap(context, bitmap, callback);
            
        } catch (Exception e) {
            Log.e("BitmapPrinter", "文本转 Bitmap 失败：" + e.getMessage());
            e.printStackTrace();
            callback.onError(context.getString(R.string.error_text_conversion_failed) + e.getMessage());
        }
    }

    /**
     * 打印文本（支持完整参数控制）
     * @param context 上下文
     * @param text 文本内容
     * @param paperWidthMM 纸张宽度（毫米）
     * @param marginMM 边距（毫米）
     * @param lineSpacing 行距倍数
     * @param letterSpacingMM 字间距（毫米）
     * @param textSizePx 字号（像素）
     * @param firstLineIndentMM 首行缩进（毫米）
     * @param maxHeightMM 最大高度限制（毫米），0表示不限制（用于标签模式）
     * @param callback 打印回调
     */
    public static void printText(Context context, String text, int paperWidthMM, float marginMM, 
                                 float lineSpacing, float letterSpacingMM, float textSizePx, float firstLineIndentMM, int maxHeightMM, PrintCallback callback) {
        Log.e("BitmapPrinter", "========== 文本转 Bitmap（参数化） ==========");
        Log.e("BitmapPrinter", "文本内容：" + text);
        Log.e("BitmapPrinter", "纸张宽度：" + paperWidthMM + "mm");
        Log.e("BitmapPrinter", "边距：" + marginMM + "mm");
        Log.e("BitmapPrinter", "行距：" + lineSpacing + "x");
        Log.e("BitmapPrinter", "字间距：" + letterSpacingMM + "mm");
        Log.e("BitmapPrinter", "字号：" + textSizePx + "px");
        Log.e("BitmapPrinter", "首行缩进：" + firstLineIndentMM + "mm");
        Log.e("BitmapPrinter", "最大高度限制：" + (maxHeightMM > 0 ? maxHeightMM + "mm" : "无限制"));
        
        try {
            Bitmap bitmap = BitmapConverter.textToBitmap(text, paperWidthMM, marginMM, lineSpacing, letterSpacingMM, textSizePx, firstLineIndentMM, maxHeightMM);
            Log.e("BitmapPrinter", "文本转 Bitmap 成功，尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
            String align = (maxHeightMM > 0) ? "R" : "C";
            printBitmap(context, bitmap, align, callback);
            
        } catch (Exception e) {
            Log.e("BitmapPrinter", "文本转 Bitmap 失败：" + e.getMessage());
            e.printStackTrace();
            callback.onError(context.getString(R.string.error_text_conversion_failed) + e.getMessage());
        }
    }

    /**
     * 打印条码（将条码转换成 Bitmap 后打印，包含下方的文字）
     * @param context 上下文
     * @param content 条码内容
     * @param format 条码格式：qr_code, data_matrix, pdf417, aztec, code128, code39, ean13, upca
     * @param callback 打印回调
     */
    public static void printBarcode(Context context, String content, String format, PrintCallback callback) {
        Log.e("BitmapPrinter", "========== 条码转 Bitmap ==========");
        Log.e("BitmapPrinter", "条码内容：" + content);
        Log.e("BitmapPrinter", "条码格式：" + format);
        
        try {
            Bitmap bitmap;
            com.google.zxing.BarcodeFormat barcodeFormat = getBarcodeFormat(format);
            
            if (barcodeFormat == null) {
                callback.onError(context.getString(R.string.error_barcode_type_unsupported) + format);
                return;
            }
            
            // 判断是2D码还是1D码
            if (is2DCode(barcodeFormat)) {
                // 生成2D码（二维码）
                bitmap = BitmapConverter.code2DToBitmap(content, barcodeFormat);
                Log.e("BitmapPrinter", "2D码转 Bitmap 成功，尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
            } else {
                // 生成1D码（带文字）
                bitmap = BitmapConverter.barcodeToBitmap(content, barcodeFormat);
                Log.e("BitmapPrinter", "1D码转 Bitmap 成功（含文字），尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
            }
            
            // 打印 Bitmap
            printBitmap(context, bitmap, callback);
            
        } catch (Exception e) {
            Log.e("BitmapPrinter", "条码转 Bitmap 失败：" + e.getMessage());
            e.printStackTrace();
            callback.onError(context.getString(R.string.error_barcode_conversion_failed) + e.getMessage());
        }
    }

    /**
     * 将格式字符串转换为 BarcodeFormat
     */
    private static com.google.zxing.BarcodeFormat getBarcodeFormat(String format) {
        if (format == null) {
            return null;
        }
        
        switch (format.toLowerCase()) {
            case "qr_code":
            case "qr":  // 兼容旧格式
                return com.google.zxing.BarcodeFormat.QR_CODE;
            case "data_matrix":
                return com.google.zxing.BarcodeFormat.DATA_MATRIX;
            case "pdf417":
                return com.google.zxing.BarcodeFormat.PDF_417;
            case "aztec":
                return com.google.zxing.BarcodeFormat.AZTEC;
            case "code128":
                return com.google.zxing.BarcodeFormat.CODE_128;
            case "code39":
                return com.google.zxing.BarcodeFormat.CODE_39;
            case "ean13":
            case "ean_13":
                return com.google.zxing.BarcodeFormat.EAN_13;
            case "upca":
            case "upc_a":
                return com.google.zxing.BarcodeFormat.UPC_A;
            default:
                return null;
        }
    }

    /**
     * 判断是否为2D码
     */
    private static boolean is2DCode(com.google.zxing.BarcodeFormat format) {
        return format == com.google.zxing.BarcodeFormat.QR_CODE ||
               format == com.google.zxing.BarcodeFormat.DATA_MATRIX ||
               format == com.google.zxing.BarcodeFormat.PDF_417 ||
               format == com.google.zxing.BarcodeFormat.AZTEC;
    }

    /**
     * 打印标签（将标签内容转换成 Bitmap 后打印）
     * @param context 上下文
     * @param content 标签内容（支持多行）
     * @param widthMM 标签宽度（毫米）
     * @param heightMM 标签高度（毫米）
     * @param callback 打印回调
     */
    public static void printLabel(Context context, String content, int widthMM, int heightMM, PrintCallback callback) {
        Log.e("BitmapPrinter", "========== 标签转 Bitmap ==========");
        Log.e("BitmapPrinter", "标签内容：" + content);
        Log.e("BitmapPrinter", "标签尺寸：" + widthMM + "x" + heightMM + " mm");
        
        try {
            // 将标签内容转换成 Bitmap
            Bitmap bitmap = BitmapConverter.labelToBitmap(content, widthMM, heightMM);
            Log.e("BitmapPrinter", "标签转 Bitmap 成功，尺寸：" + bitmap.getWidth() + "x" + bitmap.getHeight());
            
            // 打印 Bitmap
            printBitmap(context, bitmap, callback);
            
        } catch (Exception e) {
            Log.e("BitmapPrinter", "标签转 Bitmap 失败：" + e.getMessage());
            e.printStackTrace();
            callback.onError(context.getString(R.string.error_label_conversion_failed) + e.getMessage());
        }
    }

    public static Bitmap buildEscposPreviewBitmap(Bitmap src) {
        return buildEscposPreviewBitmap(null, src, false);
    }

    public static Bitmap buildEscposPreviewBitmap(Bitmap src, boolean gradient) {
        return buildEscposPreviewBitmap(null, src, gradient);
    }

    public static Bitmap buildEscposPreviewBitmap(Context context, Bitmap src, boolean gradient) {
        if (src == null) {
            return null;
        }
        try {
            EscPosPrinter printer = new EscPosPrinter((EscPosPrinterCommands) null, 203, 48f, 32);
            final int maxH = 256;
            Bitmap gammaSrc = context == null ? src : adjustBitmapGammaForDensity(context, src);
            if (gammaSrc.getHeight() <= maxH) {
                return renderEscposPreview(printer, gammaSrc, "C", gradient);
            }
            int h = gammaSrc.getHeight();
            int w = gammaSrc.getWidth();
            int printerW = printer.getPrinterWidthPx();
            int segments = (int) Math.ceil((double) h / (double) maxH);
            java.util.List<Bitmap> parts = new java.util.ArrayList<>(segments);
            int totalH = 0;
            for (int i = 0; i < segments; i++) {
                int startY = i * maxH;
                int segH = Math.min(maxH, h - startY);
                Bitmap seg = Bitmap.createBitmap(gammaSrc, 0, startY, w, segH);
                Bitmap previewSeg = renderEscposPreview(printer, seg, "C", gradient);
                if (seg != gammaSrc) {
                    seg.recycle();
                }
                parts.add(previewSeg);
                totalH += previewSeg.getHeight();
            }
            Bitmap result = Bitmap.createBitmap(printerW, totalH, Bitmap.Config.ARGB_8888);
            int[] row = new int[printerW];
            int offsetY = 0;
            for (Bitmap p : parts) {
                for (int y = 0; y < p.getHeight(); y++) {
                    p.getPixels(row, 0, printerW, 0, y, printerW, 1);
                    result.setPixels(row, 0, printerW, 0, offsetY + y, printerW, 1);
                }
                offsetY += p.getHeight();
                p.recycle();
            }
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return src;
        }
    }

    private static Bitmap renderEscposPreview(EscPosPrinter printer, Bitmap segment, String align, boolean gradient) {
        String hex = PrinterTextParserImg.bitmapToHexadecimalString(printer, segment, gradient);
        byte[] bytes = PrinterTextParserImg.hexadecimalStringToBytes(hex);
        int byteWidth = (bytes[4] & 0xFF) + ((bytes[5] & 0xFF) << 8);
        int widthPx = byteWidth * 8;
        int height = (bytes[6] & 0xFF) + ((bytes[7] & 0xFF) << 8);
        int printerW = printer.getPrinterWidthPx();
        int padLeftPx = 0;
        if ("C".equalsIgnoreCase(align)) {
            padLeftPx = Math.max(0, (printerW - widthPx) / 2);
        } else if ("R".equalsIgnoreCase(align)) {
            padLeftPx = Math.max(0, printerW - widthPx);
        }
        padLeftPx -= padLeftPx % 8;
        Bitmap out = Bitmap.createBitmap(printerW, height, Bitmap.Config.ARGB_8888);
        int[] row = new int[printerW];
        java.util.Arrays.fill(row, Color.WHITE);
        int idx = 8;
        int bytesPerLine = byteWidth;
        for (int y = 0; y < height; y++) {
            java.util.Arrays.fill(row, Color.WHITE);
            for (int j = 0; j < widthPx; j++) {
                int bIndex = idx + (j / 8);
                int bit = 1 << (7 - (j % 8));
                boolean black = (bytes[bIndex] & bit) == bit;
                int x = padLeftPx + j;
                if (x >= 0 && x < printerW) {
                    row[x] = black ? Color.BLACK : Color.WHITE;
                }
            }
            out.setPixels(row, 0, printerW, 0, y, printerW, 1);
            idx += bytesPerLine;
        }
        return out;
    }
}
