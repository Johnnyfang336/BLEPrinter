package com.bleprint.printer.native_app.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.Log;

/**
 * 将文本、标签等内容转换成 Bitmap 的工具类
 */
public class BitmapConverter {

    // 打印机宽度（像素）- 203 DPI, 48mm ≈ 384 像素
    private static final int PRINTER_WIDTH_PX = 384;
    
    // 默认字体大小
    private static final float DEFAULT_TEXT_SIZE = 32f;
    
    // 边距
    private static final int PADDING = 20;

    /**
     * 将文本转换成 Bitmap
     * @param text 要打印的文本
     * @param alignment 对齐方式：left, center, right
     * @return 生成的 Bitmap
     */
    public static Bitmap textToBitmap(String text, String alignment) {
        if (text == null || text.isEmpty()) {
            text = " ";  // 避免空文本
        }

        // 创建 Paint 对象
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(Color.BLACK);
        paint.setTextSize(DEFAULT_TEXT_SIZE);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        // 处理多行文本
        String[] lines = text.split("\n");
        
        // 计算所需高度
        Paint.FontMetrics fontMetrics = paint.getFontMetrics();
        float lineHeight = fontMetrics.descent - fontMetrics.ascent + 5;
        int totalHeight = (int)(lineHeight * lines.length) + PADDING * 2;

        // 创建 Bitmap
        Bitmap bitmap = Bitmap.createBitmap(PRINTER_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        
        // 白色背景
        canvas.drawColor(Color.WHITE);

        // 计算起始 Y 坐标
        float y = PADDING - fontMetrics.ascent;

        // 绘制每一行
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                y += lineHeight;
                continue;
            }

            // 计算文本宽度
            float textWidth = paint.measureText(line);

            // 根据对齐方式计算 X 坐标
            float x;
            switch (alignment.toLowerCase()) {
                case "center":
                    x = (PRINTER_WIDTH_PX - textWidth) / 2f;
                    break;
                case "right":
                    x = PRINTER_WIDTH_PX - textWidth - PADDING;
                    break;
                case "left":
                default:
                    x = PADDING;
                    break;
            }

            // 绘制文本
            canvas.drawText(line, x, y, paint);
            y += lineHeight;
        }

        // 先转换为灰度图，再转换为点阵图（保持灰度值）
        Bitmap grayscaleBitmap = convertToGrayscale(bitmap);
        if (grayscaleBitmap != bitmap && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        
        // convertToDotMatrix 现在直接返回灰度图，不进行二值化
        Bitmap dotMatrixBitmap = convertToDotMatrix(grayscaleBitmap);
        // dotMatrixBitmap 就是 grayscaleBitmap，不需要回收 grayscaleBitmap
        
        return dotMatrixBitmap;
    }

    /**
     * 将文本转换成 Bitmap（支持自定义字体大小）
     * @param text 要打印的文本
     * @param alignment 对齐方式：left, center, right
     * @param textSize 字体大小
     * @return 生成的 Bitmap
     */
    public static Bitmap textToBitmap(String text, String alignment, float textSize) {
        if (text == null || text.isEmpty()) {
            text = " ";
        }

        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(Color.BLACK);
        paint.setTextSize(textSize);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        String[] lines = text.split("\n");
        
        Paint.FontMetrics fontMetrics = paint.getFontMetrics();
        float lineHeight = fontMetrics.descent - fontMetrics.ascent + 5;
        int totalHeight = (int)(lineHeight * lines.length) + PADDING * 2;

        Bitmap bitmap = Bitmap.createBitmap(PRINTER_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);

        float y = PADDING - fontMetrics.ascent;

        for (String line : lines) {
            if (line.trim().isEmpty()) {
                y += lineHeight;
                continue;
            }

            float textWidth = paint.measureText(line);
            float x;
            
            switch (alignment.toLowerCase()) {
                case "center":
                    x = (PRINTER_WIDTH_PX - textWidth) / 2f;
                    break;
                case "right":
                    x = PRINTER_WIDTH_PX - textWidth - PADDING;
                    break;
                case "left":
                default:
                    x = PADDING;
                    break;
            }

            canvas.drawText(line, x, y, paint);
            y += lineHeight;
        }

        // 先转换为灰度图，再转换为点阵图（保持灰度值）
        Bitmap grayscaleBitmap = convertToGrayscale(bitmap);
        if (grayscaleBitmap != bitmap && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        
        // convertToDotMatrix 现在直接返回灰度图，不进行二值化
        Bitmap dotMatrixBitmap = convertToDotMatrix(grayscaleBitmap);
        // dotMatrixBitmap 就是 grayscaleBitmap，不需要回收 grayscaleBitmap
        
        return dotMatrixBitmap;
    }

    /**
     * 将文本转换成 Bitmap（支持完整参数控制）
     * @param text 要打印的文本
     * @param paperWidthMM 纸张宽度（毫米）
     * @param marginMM 边距（毫米）
     * @param lineSpacing 行距倍数
     * @param letterSpacingMM 字间距（毫米）
     * @param textSizePx 字号（像素）
     * @param firstLineIndentMM 首行缩进（毫米）
     * @param maxHeightMM 最大高度限制（毫米），0表示不限制
     * @return 生成的 Bitmap
     */
    public static Bitmap textToBitmap(String text, int paperWidthMM, float marginMM, 
                                      float lineSpacing, float letterSpacingMM, float textSizePx, float firstLineIndentMM, int maxHeightMM) {
        if (text == null || text.isEmpty()) {
            text = " ";
        }

        // 转换毫米为像素 (203 DPI: 1mm ≈ 8 像素)
        int paperWidthPx = paperWidthMM * 8;
        int marginPx = (int)(marginMM * 8);
        float letterSpacingPx = letterSpacingMM * 8;
        float firstLineIndentPx = firstLineIndentMM * 8;

        // 创建 Paint 对象
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(Color.BLACK);
        paint.setTextSize(textSizePx);  // 使用传入的字号
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        // 处理多行文本
        String[] lines = text.split("\n");
        
        // 计算行高（应用行距倍数）
        Paint.FontMetrics fontMetrics = paint.getFontMetrics();
        float baseLineHeight = fontMetrics.descent - fontMetrics.ascent;
        float lineHeight = baseLineHeight * lineSpacing;

        // 计算总高度
        int totalHeight = (int)(lineHeight * lines.length) + marginPx * 2;

        // 内容区域宽度（最终生成的位图宽度 = 内容宽度 = 纸张宽度 - 双边距）
        int contentWidthPx = Math.max(1, paperWidthPx - marginPx * 2);

        // 创建 Bitmap（使用内容宽度作为位图宽度）
        Bitmap bitmap = Bitmap.createBitmap(contentWidthPx, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        
        // ========== 智能换行处理 ==========
        // 将原始行拆分成适合打印宽度的多行
        java.util.List<String> wrappedLines = wrapTextLines(lines, paint, contentWidthPx, letterSpacingPx);
        
        Log.e("BitmapConverter", "智能换行完成 - 原始行数: " + lines.length + ", 换行后: " + wrappedLines.size());
        
        // ========== 高度限制处理（标签模式） ==========
        if (maxHeightMM > 0) {
            // 计算最大可用高度（减去上下边距）
            int maxHeightPx = (int)(maxHeightMM * 8);
            int availableHeightPx = maxHeightPx - marginPx * 2;
            
            // 计算最大行数
            int maxLines = (int)(availableHeightPx / lineHeight);
            if (maxLines <= 0) {
                maxLines = 1;  // 至少保留一行
            }
            
            Log.e("BitmapConverter", "高度限制: " + maxHeightMM + "mm (" + maxHeightPx + "px), 可用高度: " + availableHeightPx + "px, 最大行数: " + maxLines);
            
            // 如果行数超过限制，截取前 maxLines 行
            if (wrappedLines.size() > maxLines) {
                Log.e("BitmapConverter", "行数超过限制，从 " + wrappedLines.size() + " 行截取到 " + maxLines + " 行");
                wrappedLines = wrappedLines.subList(0, maxLines);
            }
        }
        
        // 重新计算总高度（基于换行和截取后的行数）
        totalHeight = (int)(lineHeight * wrappedLines.size()) + marginPx * 2;
        
        // 如果设置了最大高度限制，确保总高度不超过限制
        if (maxHeightMM > 0) {
            int maxHeightPx = (int)(maxHeightMM * 8);
            if (totalHeight > maxHeightPx) {
                totalHeight = maxHeightPx;
                Log.e("BitmapConverter", "总高度超过限制，限制为: " + totalHeight + "px");
            }
        }
        
        // 重新创建 Bitmap（使用新的高度，宽度保持为内容宽度）
        bitmap = Bitmap.createBitmap(contentWidthPx, totalHeight, Bitmap.Config.ARGB_8888);
        canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        
        Log.e("BitmapConverter", "重新创建 Bitmap - 内容宽度: " + contentWidthPx + "px, 原始纸宽: " + paperWidthPx + "px (" + paperWidthMM + "mm), 高度: " + totalHeight + "px");
        
        // 计算起始 Y 坐标
        float y = marginPx - fontMetrics.ascent;

        // 绘制每一行（换行后的）
        for (int i = 0; i < wrappedLines.size(); i++) {
            String line = wrappedLines.get(i);
            
            if (line.trim().isEmpty()) {
                y += lineHeight;
                continue;
            }

            // 计算起始 X 坐标（只有第一行应用首行缩进；横向不再包含边距像素）
            float startX = 0f;
            if (i == 0 && firstLineIndentPx > 0) {
                startX += firstLineIndentPx;
            }

            // 如果有字间距，手动绘制每个字符
            if (letterSpacingPx > 0.1f) {
                float x = startX;
                
                for (char c : line.toCharArray()) {
                    String charStr = String.valueOf(c);
                    canvas.drawText(charStr, x, y, paint);
                    x += paint.measureText(charStr) + letterSpacingPx;
                }
            } else {
                // 没有字间距，直接绘制整行（左对齐）
                canvas.drawText(line, startX, y, paint);
            }

            y += lineHeight;
        }

        // 先转换为灰度图，再转换为点阵图（保持灰度值）
        Bitmap grayscaleBitmap = convertToGrayscale(bitmap);
        if (grayscaleBitmap != bitmap && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        
        // convertToDotMatrix 现在直接返回灰度图，不进行二值化
        Bitmap dotMatrixBitmap = convertToDotMatrix(grayscaleBitmap);
        // dotMatrixBitmap 就是 grayscaleBitmap，不需要回收 grayscaleBitmap
        
        return dotMatrixBitmap;
    }
    
    /**
     * 智能换行：将文本按照指定宽度自动折行
     * 保留用户手动的换行符，同时对过长的行自动折行
     * 
     * @param originalLines 原始文本行（按 \n 分割）
     * @param paint 绘制 Paint
     * @param maxWidth 最大宽度（像素）
     * @param letterSpacingPx 字间距（像素）
     * @return 换行后的文本行列表
     */
    private static java.util.List<String> wrapTextLines(String[] originalLines, Paint paint, 
                                                         int maxWidth, float letterSpacingPx) {
        java.util.List<String> wrappedLines = new java.util.ArrayList<>();
        
        Log.e("BitmapConverter", "开始智能换行 - 最大宽度: " + maxWidth + "px");
        
        for (int lineNum = 0; lineNum < originalLines.length; lineNum++) {
            String originalLine = originalLines[lineNum];
            
            // 保留空行
            if (originalLine.isEmpty()) {
                wrappedLines.add("");
                Log.e("BitmapConverter", "  原始行[" + lineNum + "]: 空行（保留）");
                continue;
            }
            
            // 如果是纯空格行，也保留
            if (originalLine.trim().isEmpty()) {
                wrappedLines.add("");
                Log.e("BitmapConverter", "  原始行[" + lineNum + "]: 纯空格行（保留为空行）");
                continue;
            }
            
            // 对每一行进行智能折行
            StringBuilder currentLine = new StringBuilder();
            float currentWidth = 0;
            int wrapCount = 0;
            
            for (int i = 0; i < originalLine.length(); i++) {
                char c = originalLine.charAt(i);
                String charStr = String.valueOf(c);
                float charWidth = paint.measureText(charStr);
                float charTotalWidth = charWidth + letterSpacingPx;
                
                // 检查是否会超出宽度
                if (currentWidth + charTotalWidth > maxWidth && currentLine.length() > 0) {
                    // 当前行已满，保存并开始新行
                    wrappedLines.add(currentLine.toString());
                    wrapCount++;
                    currentLine = new StringBuilder();
                    currentWidth = 0;
                }
                
                // 添加字符到当前行
                currentLine.append(c);
                currentWidth += charTotalWidth;
            }
            
            // 添加最后一行（如果有内容）
            if (currentLine.length() > 0) {
                wrappedLines.add(currentLine.toString());
                wrapCount++;
            }
            
            Log.e("BitmapConverter", "  原始行[" + lineNum + "]: 长度" + originalLine.length() + " → 拆分为" + wrapCount + "行");
        }
        
        return wrappedLines;
    }

    /**
     * 将一维码转换成 Bitmap（包含条码和下方的文字）
     * @param content 条码内容
     * @param format 条码格式（BarcodeFormat）
     * @return 生成的 Bitmap（条码+文字）
     */
    public static Bitmap barcodeToBitmap(String content, com.google.zxing.BarcodeFormat format) {
        if (content == null || content.isEmpty()) {
            content = "123456";  // 默认内容
        }

        try {
            // 验证并准备内容
            String validatedContent = validateBarcodeContent(content, format);
            if (validatedContent == null) {
                return createErrorBitmap("Invalid barcode format for " + format.name());
            }

            // 使用 ZXing 生成条码
            com.journeyapps.barcodescanner.BarcodeEncoder barcodeEncoder = 
                new com.journeyapps.barcodescanner.BarcodeEncoder();
            
            // 生成条码 Bitmap
            Bitmap barcodeBitmap = barcodeEncoder.encodeBitmap(
                validatedContent, 
                format, 
                PRINTER_WIDTH_PX - PADDING * 2,  // 条码宽度（留边距）
                150  // 条码高度
            );

            // 创建文字 Paint
            Paint textPaint = new Paint();
            textPaint.setAntiAlias(true);
            textPaint.setColor(Color.BLACK);
            textPaint.setTextSize(24f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));

            // 计算文字高度
            Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            float textHeight = fontMetrics.descent - fontMetrics.ascent + 10;

            // 计算总高度（条码 + 间距 + 文字 + 边距）
            int totalHeight = barcodeBitmap.getHeight() + (int)textHeight + PADDING * 3;

            // 创建最终的 Bitmap
            Bitmap finalBitmap = Bitmap.createBitmap(PRINTER_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(finalBitmap);
            canvas.drawColor(Color.WHITE);

            // 绘制条码（居中）
            int barcodeX = PADDING;
            int barcodeY = PADDING;
            canvas.drawBitmap(barcodeBitmap, barcodeX, barcodeY, null);

            // 绘制文字（条码下方，居中）
            float textX = PRINTER_WIDTH_PX / 2f;
            float textY = barcodeY + barcodeBitmap.getHeight() + PADDING - fontMetrics.ascent;
            canvas.drawText(content, textX, textY, textPaint);

            return finalBitmap;

        } catch (Exception e) {
            e.printStackTrace();
            // 如果生成失败，返回一个带错误信息的 Bitmap
            return createErrorBitmap("Barcode generation failed: " + e.getMessage());
        }
    }

    public static Bitmap barcodeToBitmap(String content, com.google.zxing.BarcodeFormat format, int contentWidthPx) {
        if (content == null || content.isEmpty()) {
            content = "123456";
        }
        try {
            String validatedContent = validateBarcodeContent(content, format);
            if (validatedContent == null) {
                return createErrorBitmap("Invalid barcode format for " + format.name());
            }
            com.journeyapps.barcodescanner.BarcodeEncoder barcodeEncoder = new com.journeyapps.barcodescanner.BarcodeEncoder();
            int widthPx = Math.max(8, contentWidthPx - (contentWidthPx % 8));
            int heightPx = Math.max(50, Math.round(widthPx / 3f));
            Bitmap barcodeBitmap = barcodeEncoder.encodeBitmap(validatedContent, format, widthPx, heightPx);
            android.graphics.Paint textPaint = new android.graphics.Paint();
            textPaint.setAntiAlias(true);
            textPaint.setColor(android.graphics.Color.BLACK);
            textPaint.setTextSize(24f);
            textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            textPaint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.NORMAL));
            android.graphics.Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textHeight = fm.descent - fm.ascent + 10;
            int totalHeight = barcodeBitmap.getHeight() + (int) textHeight + PADDING * 2;
            Bitmap finalBitmap = Bitmap.createBitmap(widthPx, totalHeight, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(finalBitmap);
            canvas.drawColor(android.graphics.Color.WHITE);
            int barcodeX = 0;
            int barcodeY = PADDING;
            canvas.drawBitmap(barcodeBitmap, barcodeX, barcodeY, null);
            float textX = widthPx / 2f;
            float textY = barcodeY + barcodeBitmap.getHeight() + PADDING - fm.ascent;
            canvas.drawText(content, textX, textY, textPaint);
            return finalBitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return createErrorBitmap("Barcode generation failed: " + e.getMessage());
        }
    }

    /**
     * 将二维码转换成 Bitmap（居中显示）
     * @param content 二维码内容
     * @return 生成的 Bitmap
     */
    public static Bitmap qrCodeToBitmap(String content) {
        return code2DToBitmap(content, com.google.zxing.BarcodeFormat.QR_CODE);
    }

    /**
     * 将2D码（二维码）转换成 Bitmap（居中显示）
     * @param content 条码内容
     * @param format 条码格式
     * @return 生成的 Bitmap
     */
    public static Bitmap code2DToBitmap(String content, com.google.zxing.BarcodeFormat format) {
        if (content == null || content.isEmpty()) {
            content = "https://example.com";  // 默认内容
        }

        try {
            // 使用 ZXing 生成二维码
            com.journeyapps.barcodescanner.BarcodeEncoder barcodeEncoder = 
                new com.journeyapps.barcodescanner.BarcodeEncoder();
            
            // 二维码尺寸（正方形）
            int codeSize = PRINTER_WIDTH_PX - PADDING * 4;
            
            // 生成二维码 Bitmap
            Bitmap codeBitmap = barcodeEncoder.encodeBitmap(
                content, 
                format, 
                codeSize, 
                codeSize
            );

            // 创建最终的 Bitmap（添加边距）
            int totalHeight = codeSize + PADDING * 2;
            Bitmap finalBitmap = Bitmap.createBitmap(PRINTER_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(finalBitmap);
            canvas.drawColor(Color.WHITE);

            // 绘制二维码（居中）
            int codeX = (PRINTER_WIDTH_PX - codeSize) / 2;
            int codeY = PADDING;
            canvas.drawBitmap(codeBitmap, codeX, codeY, null);

            return finalBitmap;

        } catch (Exception e) {
            e.printStackTrace();
            return createErrorBitmap("2D code generation failed: " + e.getMessage());
        }
    }

    public static Bitmap code2DToBitmap(String content, com.google.zxing.BarcodeFormat format, int contentWidthPx) {
        if (content == null || content.isEmpty()) {
            content = "https://example.com";
        }
        try {
            com.journeyapps.barcodescanner.BarcodeEncoder barcodeEncoder = new com.journeyapps.barcodescanner.BarcodeEncoder();
            int sizePx = Math.max(8, contentWidthPx - (contentWidthPx % 8));
            Bitmap codeBitmap = barcodeEncoder.encodeBitmap(content, format, sizePx, sizePx);
            return codeBitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return createErrorBitmap("2D code generation failed: " + e.getMessage());
        }
    }

    /**
     * 验证并准备条码内容
     * @param content 原始内容
     * @param format 条码格式
     * @return 验证后的内容，如果格式不正确返回 null
     */
    private static String validateBarcodeContent(String content, com.google.zxing.BarcodeFormat format) {
        if (content == null || content.isEmpty()) {
            return null;
        }

        // 移除所有空格和特殊字符，只保留数字
        String cleaned = content.replaceAll("[^0-9]", "");

        switch (format) {
            case EAN_13:
                // EAN-13 需要12位数字（会自动计算第13位校验位）
                if (cleaned.length() == 12) {
                    return cleaned;
                } else if (cleaned.length() == 13) {
                    // 如果输入了13位，使用前12位（ZXing会自动计算校验位）
                    return cleaned.substring(0, 12);
                } else if (cleaned.length() > 13) {
                    // 如果超过13位，使用前12位
                    return cleaned.substring(0, 12);
                } else {
                    // 长度不足
                    return null;
                }

            case UPC_A:
                // UPC-A 需要11位数字（会自动计算第12位校验位）
                if (cleaned.length() == 11) {
                    return cleaned;
                } else if (cleaned.length() == 12) {
                    // 如果输入了12位，使用前11位（ZXing会自动计算校验位）
                    return cleaned.substring(0, 11);
                } else if (cleaned.length() > 12) {
                    // 如果超过12位，使用前11位
                    return cleaned.substring(0, 11);
                } else {
                    // 长度不足
                    return null;
                }

            case CODE_39:
                // Code 39 支持字母和数字，但必须以*开头和结尾
                // 如果内容不包含*，自动添加
                if (!content.startsWith("*")) {
                    content = "*" + content;
                }
                if (!content.endsWith("*")) {
                    content = content + "*";
                }
                return content;

            case CODE_128:
            default:
                // Code 128 和其他格式，直接返回原始内容
                return content;
        }
    }

    /**
     * 创建错误信息 Bitmap
     */
    private static Bitmap createErrorBitmap(String errorMessage) {
        Bitmap bitmap = Bitmap.createBitmap(PRINTER_WIDTH_PX, 100, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);

        Paint paint = new Paint();
        paint.setColor(Color.RED);
        paint.setTextSize(20f);
        paint.setAntiAlias(true);

        canvas.drawText(errorMessage, PADDING, 50, paint);
        return bitmap;
    }

    /**
     * 将标签内容转换成 Bitmap
     * @param content 标签内容（支持多行）
     * @param widthMM 标签宽度（毫米）
     * @param heightMM 标签高度（毫米）
     * @return 生成的 Bitmap
     */
    public static Bitmap labelToBitmap(String content, int widthMM, int heightMM) {
        if (content == null || content.isEmpty()) {
            content = "Label Content";
        }

        // 将毫米转换为像素 (203 DPI: 1mm ≈ 8 像素)
        int widthPx = (int)(widthMM * 8);
        int heightPx = (int)(heightMM * 8);

        // 限制最大宽度为打印机宽度
        if (widthPx > PRINTER_WIDTH_PX) {
            widthPx = PRINTER_WIDTH_PX;
        }

        // 最小高度
        if (heightPx < 100) {
            heightPx = 100;
        }

        // 创建 Bitmap
        Bitmap bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        
        // 白色背景
        canvas.drawColor(Color.WHITE);

        // 绘制边框
        Paint borderPaint = new Paint();
        borderPaint.setColor(Color.BLACK);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2);
        borderPaint.setAntiAlias(true);
        canvas.drawRect(5, 5, widthPx - 5, heightPx - 5, borderPaint);

        // 绘制虚线分隔（顶部）
        Paint dashPaint = new Paint();
        dashPaint.setColor(Color.GRAY);
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStrokeWidth(1);
        dashPaint.setAntiAlias(true);
        // 简单的虚线效果
        for (int i = 10; i < widthPx - 10; i += 10) {
            canvas.drawLine(i, 35, i + 5, 35, dashPaint);
        }

        // 创建文字 Paint
        Paint textPaint = new Paint();
        textPaint.setAntiAlias(true);
        textPaint.setColor(Color.BLACK);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        // 处理多行文本
        String[] lines = content.split("\n");
        
        // 根据内容行数和标签高度自动调整字号
        float textSize = calculateTextSize(lines.length, heightPx);
        textPaint.setTextSize(textSize);

        // 计算文字区域
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float lineHeight = fontMetrics.descent - fontMetrics.ascent + 8;
        float totalTextHeight = lineHeight * lines.length;

        // 文字从顶部虚线下方开始，垂直居中
        float startY = 40 + (heightPx - 40 - 10 - totalTextHeight) / 2f - fontMetrics.ascent;

        // 绘制每一行文字
        float centerX = widthPx / 2f;
        float currentY = startY;

        for (String line : lines) {
            if (line.trim().isEmpty()) {
                currentY += lineHeight;
                continue;
            }

            // 如果文字太长，自动缩小字号
            float textWidth = textPaint.measureText(line);
            if (textWidth > widthPx - 30) {
                float scale = (widthPx - 30) / textWidth;
                textPaint.setTextSize(textSize * scale);
            }

            canvas.drawText(line.trim(), centerX, currentY, textPaint);
            currentY += lineHeight;

            // 恢复字号
            textPaint.setTextSize(textSize);
        }

        // 先转换为灰度图，再转换为点阵图（保持灰度值）
        Bitmap grayscaleBitmap = convertToGrayscale(bitmap);
        if (grayscaleBitmap != bitmap && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        
        // convertToDotMatrix 现在直接返回灰度图，不进行二值化
        Bitmap dotMatrixBitmap = convertToDotMatrix(grayscaleBitmap);
        // dotMatrixBitmap 就是 grayscaleBitmap，不需要回收 grayscaleBitmap
        
        return dotMatrixBitmap;
    }

    /**
     * 根据内容行数和标签高度计算合适的字号
     */
    private static float calculateTextSize(int lineCount, int heightPx) {
        // 可用高度（去除边框和虚线）
        float availableHeight = heightPx - 60;
        
        // 根据行数计算每行可用高度
        float heightPerLine = availableHeight / lineCount;
        
        // 字号约为行高的 0.6 倍
        float textSize = heightPerLine * 0.6f;
        
        // 限制字号范围
        if (textSize < 25) textSize = 25;
        if (textSize > 40) textSize = 40;
        
        return textSize;
    }

    /**
     * 获取打印机宽度（像素）
     */
    public static int getPrinterWidthPx() {
        return PRINTER_WIDTH_PX;
    }

    /**
     * 将位图转换为灰度图
     * 使用精确的灰度转换，将彩色位图转换为灰度位图（保留灰度值 0-255）
     * 
     * @param src 原始位图
     * @return 灰度位图（每个像素的 RGB 值相同，表示灰度值）
     */
    public static Bitmap convertToGrayscale(Bitmap src) {
        if (src == null) {
            return null;
        }

        int w = src.getWidth();
        int h = src.getHeight();
        Bitmap dst = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);

        // 使用标准灰度转换（0.3R + 0.59G + 0.11B）
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int pixel = src.getPixel(x, y);
                int red = Color.red(pixel);
                int green = Color.green(pixel);
                int blue = Color.blue(pixel);

                // 转换为灰度值（标准权重：0.3R + 0.59G + 0.11B）
                int gray = (int) (red * 0.3 + green * 0.59 + blue * 0.11);
                
                // 确保灰度值在 0-255 范围内
                if (gray < 0) gray = 0;
                if (gray > 255) gray = 255;

                // 创建灰度像素（RGB 值相同）
                int grayPixel = Color.rgb(gray, gray, gray);
                dst.setPixel(x, y, grayPixel);
            }
        }

        return dst;
    }

    /**
     * 将灰度图转换为点阵图
     * 保持灰度值不变，直接返回灰度图（不进行二值化）
     * 
     * @param src 灰度位图
     * @return 点阵图（保持灰度值，与输入灰度图一致）
     */
    public static Bitmap convertToDotMatrix(Bitmap src) {
        if (src == null) {
            return null;
        }

        // 直接返回灰度图，保持灰度值不变
        // 不进行二值化处理，让打印库在转换时处理
        return src;
    }
}
