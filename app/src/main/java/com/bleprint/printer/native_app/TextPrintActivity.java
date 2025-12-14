package com.bleprint.printer.native_app;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.LeadingMarginSpan;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.bleprint.printer.native_app.utils.BluetoothManager;
import com.bleprint.printer.native_app.utils.BitmapConverter;
import com.bleprint.printer.native_app.utils.BitmapPrinterHelper;

public class TextPrintActivity extends AppCompatActivity {

    // 参数类型枚举
    enum ParamType {
        WIDTH,              // 宽度
        MARGIN,             // 边距
        LINE_SPACING,       // 行距
        LETTER_SPACING,     // 字间距
        TEXT_SIZE,          // 字号
        FIRST_LINE_INDENT   // 首行缩进
    }

    // UI 组件
    private EditText editTextInput;
    private MaterialButton btnPrint, btnPreview;
    private Button btnParamWidth, btnParamMargin, btnParamLineSpacing, btnParamLetterSpacing, btnParamTextSize, btnParamFirstLineIndent;
    private SeekBar seekBarParam;
    private TextView tvSeekBarMin, tvSeekBarMax;
    private Spinner spinnerPrintMode;
    
    // 当前选中的参数类型
    private ParamType currentParamType = ParamType.WIDTH;
    
    // 参数值
    private int paperWidthMM = 55;
    private float marginMM = 3.5f;
    private float lineSpacing = 1.5f;     // 行距 1.0-3.0x
    private float letterSpacingMM = 0f;   // 字间距 0-5mm
    private float textSizePx = 32f;       // 字号 16-72px
    private float firstLineIndentMM = 0f; // 首行缩进 0-30mm
    
    // 打印模式
    private static final int MODE_TEXT = 0;
    private static final int MODE_LABEL_30 = 1;
    private static final int MODE_LABEL_50 = 2;
    private static final int MODE_LABEL_60 = 3;
    private static final int MODE_CUSTOM = 4;
    
    private int currentPrintMode = MODE_TEXT;
    private int customLabelLength = 30;  // 自定义标签长度（mm）
    
    // SharedPreferences
    private static final String PREFS_NAME = "TextPrintSettings";
    private static final String KEY_PRINT_MODE = "print_mode";
    private static final String KEY_CUSTOM_LENGTH = "custom_label_length";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_text_print);

        initViews();
        setupListeners();
        loadSettings();
        
        // 初始化为宽度参数
        switchToParam(ParamType.WIDTH);
    }

    private void initViews() {
        editTextInput = findViewById(R.id.edit_text_input);
        btnPrint = findViewById(R.id.btn_print);
        btnPreview = findViewById(R.id.btn_preview);
        
        // 参数按钮
        btnParamWidth = findViewById(R.id.btn_param_width);
        btnParamMargin = findViewById(R.id.btn_param_margin);
        btnParamLineSpacing = findViewById(R.id.btn_param_line_spacing);
        btnParamLetterSpacing = findViewById(R.id.btn_param_letter_spacing);
        btnParamTextSize = findViewById(R.id.btn_param_text_size);
        btnParamFirstLineIndent = findViewById(R.id.btn_param_first_line_indent);
        
        // SeekBar 和标签
        seekBarParam = findViewById(R.id.seekbar_param);
        tvSeekBarMin = findViewById(R.id.tv_seekbar_min);
        tvSeekBarMax = findViewById(R.id.tv_seekbar_max);
        
        // 打印模式 Spinner
        spinnerPrintMode = findViewById(R.id.spinner_print_mode);
        setupPrintModeSpinner();
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // 参数按钮点击事件
        btnParamWidth.setOnClickListener(v -> switchToParam(ParamType.WIDTH));
        btnParamMargin.setOnClickListener(v -> switchToParam(ParamType.MARGIN));
        btnParamLineSpacing.setOnClickListener(v -> switchToParam(ParamType.LINE_SPACING));
        btnParamLetterSpacing.setOnClickListener(v -> switchToParam(ParamType.LETTER_SPACING));
        btnParamTextSize.setOnClickListener(v -> switchToParam(ParamType.TEXT_SIZE));
        btnParamFirstLineIndent.setOnClickListener(v -> switchToParam(ParamType.FIRST_LINE_INDENT));

        // SeekBar 滑动事件
        seekBarParam.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                
                switch (currentParamType) {
                    case WIDTH:
                        paperWidthMM = progress;
                        btnParamWidth.setText(getString(R.string.param_width) + "\n" + paperWidthMM + "mm");
                        updateEditTextWidth();
                        break;
                        
                    case MARGIN:
                        marginMM = progress / 2.0f;
                        btnParamMargin.setText(getString(R.string.param_margin) + "\n" + marginMM + "mm");
                        updateEditTextMargin();
                        break;
                        
                    case LINE_SPACING:
                        lineSpacing = progress / 10.0f;
                        String lineSpacingText = String.format("%.1f", lineSpacing);
                        btnParamLineSpacing.setText(getString(R.string.param_line_spacing) + "\n" + lineSpacingText + "x");
                        updateEditTextLineSpacing();
                        break;
                        
                    case LETTER_SPACING:
                        letterSpacingMM = progress / 2.0f;
                        btnParamLetterSpacing.setText(getString(R.string.param_letter_spacing) + "\n" + letterSpacingMM + "mm");
                        updateEditTextLetterSpacing();
                        break;
                        
                    case TEXT_SIZE:
                        textSizePx = progress;
                        btnParamTextSize.setText(getString(R.string.param_text_size) + "\n" + (int)textSizePx + "px");
                        updateEditTextSize();
                        break;
                        
                    case FIRST_LINE_INDENT:
                        firstLineIndentMM = progress;
                        btnParamFirstLineIndent.setText(getString(R.string.param_first_line_indent) + "\n" + (int)firstLineIndentMM + "mm");
                        updateEditTextFirstLineIndent();
                        break;
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // 预览按钮
        btnPreview.setOnClickListener(v -> showPrintPreview());
        
        // 打印按钮
        btnPrint.setOnClickListener(v -> handlePrint());
    }

    /**
     * 切换到指定参数
     */
    private void switchToParam(ParamType paramType) {
        currentParamType = paramType;
        
        // 更新 SeekBar 配置
        switch (paramType) {
            case WIDTH:
                if (currentPrintMode == MODE_TEXT) {
                    tvSeekBarMin.setText("30mm");
                    tvSeekBarMax.setText("55mm");
                    seekBarParam.setMin(30);
                    seekBarParam.setMax(55);
                } else {
                    tvSeekBarMin.setText("30mm");
                    tvSeekBarMax.setText("50mm");
                    seekBarParam.setMin(30);
                    seekBarParam.setMax(50);
                    if (paperWidthMM > 50) paperWidthMM = 50;
                }
                seekBarParam.setProgress(paperWidthMM);
                btnParamWidth.setText(getString(R.string.param_width) + "\n" + paperWidthMM + "mm");
                break;
                
            case MARGIN:
                float minMargin = 3.5f;
                tvSeekBarMin.setText(String.format("%.1fmm", minMargin));
                tvSeekBarMax.setText("10mm");
                seekBarParam.setMin((int)(minMargin * 2));
                seekBarParam.setMax(20);
                if (marginMM < minMargin) marginMM = minMargin;
                seekBarParam.setProgress((int)(marginMM * 2));
                btnParamMargin.setText(getString(R.string.param_margin) + "\n" + marginMM + "mm");
                break;
                
            case LINE_SPACING:
                tvSeekBarMin.setText("1.0x");
                tvSeekBarMax.setText("3.0x");
                seekBarParam.setMin(10);
                seekBarParam.setMax(30);  // 1.0-3.0x，步进0.1x
                seekBarParam.setProgress((int)(lineSpacing * 10));
                String lineSpacingText = String.format("%.1f", lineSpacing);
                btnParamLineSpacing.setText(getString(R.string.param_line_spacing) + "\n" + lineSpacingText + "x");
                break;
                
            case LETTER_SPACING:
                tvSeekBarMin.setText("0mm");
                tvSeekBarMax.setText("5mm");
                seekBarParam.setMin(0);
                seekBarParam.setMax(10);  // 0-5mm，步进0.5mm
                seekBarParam.setProgress((int)(letterSpacingMM * 2));
                btnParamLetterSpacing.setText(getString(R.string.param_letter_spacing) + "\n" + letterSpacingMM + "mm");
                break;
                
            case TEXT_SIZE:
                tvSeekBarMin.setText("25px");
                tvSeekBarMax.setText("72px");
                seekBarParam.setMin(25);
                seekBarParam.setMax(72);  // 16-72px
                if (textSizePx < 25f) textSizePx = 25f;
                seekBarParam.setProgress((int)textSizePx);
                btnParamTextSize.setText(getString(R.string.param_text_size) + "\n" + (int)textSizePx + "px");
                break;
                
            case FIRST_LINE_INDENT:
                tvSeekBarMin.setText("0mm");
                tvSeekBarMax.setText("30mm");
                seekBarParam.setMin(0);
                seekBarParam.setMax(30);  // 0-30mm
                seekBarParam.setProgress((int)firstLineIndentMM);
                btnParamFirstLineIndent.setText(getString(R.string.param_first_line_indent) + "\n" + (int)firstLineIndentMM + "mm");
                break;
        }
        
        // 更新按钮选中状态
        updateButtonStates();
    }

    /**
     * 更新按钮选中状态
     */
    private void updateButtonStates() {
        // 重置所有按钮
        resetButtonStyle(btnParamWidth);
        resetButtonStyle(btnParamMargin);
        resetButtonStyle(btnParamLineSpacing);
        resetButtonStyle(btnParamLetterSpacing);
        resetButtonStyle(btnParamTextSize);
        resetButtonStyle(btnParamFirstLineIndent);
        
        // 高亮选中的按钮
        Button selectedButton = null;
        switch (currentParamType) {
            case WIDTH: selectedButton = btnParamWidth; break;
            case MARGIN: selectedButton = btnParamMargin; break;
            case LINE_SPACING: selectedButton = btnParamLineSpacing; break;
            case LETTER_SPACING: selectedButton = btnParamLetterSpacing; break;
            case TEXT_SIZE: selectedButton = btnParamTextSize; break;
            case FIRST_LINE_INDENT: selectedButton = btnParamFirstLineIndent; break;
        }
        
        if (selectedButton != null) {
            highlightButtonStyle(selectedButton);
        }
    }

    private void resetButtonStyle(Button button) {
        button.setBackgroundResource(R.drawable.bg_param_button_normal);
        button.setTextColor(getColor(R.color.slate_600));
        button.setTypeface(null, Typeface.NORMAL);
    }

    private void highlightButtonStyle(Button button) {
        button.setBackgroundResource(R.drawable.bg_param_button_selected);
        button.setTextColor(getColor(R.color.blue_600));
        button.setTypeface(null, Typeface.BOLD);
    }

    /**
     * 更新编辑框宽度
     */
    private void updateEditTextWidth() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        
        // 计算总宽度（屏幕像素）
        int totalWidthPx = (int)(paperWidthMM / 25.4f * metrics.xdpi);
        
        // 减去边距
        int marginPx = (int)(marginMM / 25.4f * metrics.xdpi);
        int contentWidthPx = totalWidthPx - marginPx * 2;
        
        // 设置宽度
        ViewGroup.LayoutParams params = editTextInput.getLayoutParams();
        params.width = contentWidthPx;
        editTextInput.setLayoutParams(params);
    }

    /**
     * 更新编辑框边距
     */
    private void updateEditTextMargin() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int marginPx = (int)(marginMM / 25.4f * metrics.xdpi);
        
        // 设置内边距
        editTextInput.setPadding(marginPx, marginPx, marginPx, marginPx);
        
        // 同时更新宽度（因为边距变化会影响内容区域）
        updateEditTextWidth();
    }

    /**
     * 更新编辑框行距
     */
    private void updateEditTextLineSpacing() {
        editTextInput.setLineSpacing(0, lineSpacing);
    }

    /**
     * 更新编辑框字间距
     */
    private void updateEditTextLetterSpacing() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // letterSpacing 是相对于字号的比例
            float currentTextSize = editTextInput.getTextSize();
            float textSizeMM = currentTextSize / (getResources().getDisplayMetrics().xdpi / 25.4f);
            float letterSpacingEm = letterSpacingMM / textSizeMM;
            editTextInput.setLetterSpacing(letterSpacingEm);
        }
    }

    /**
     * 更新编辑框字号
     */
    private void updateEditTextSize() {
        editTextInput.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSizePx);
        
        // 字号变化后需要重新计算字间距
        updateEditTextLetterSpacing();
    }

    /**
     * 更新编辑框首行缩进
     */
    private void updateEditTextFirstLineIndent() {
        String text = editTextInput.getText().toString();
        if (text.isEmpty()) {
            return;
        }
        
        // 计算缩进像素值
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int indentPx = (int)(firstLineIndentMM / 25.4f * metrics.xdpi);
        
        if (indentPx == 0) {
            // 如果缩进为0，移除span，恢复普通文本
            editTextInput.setText(text);
            return;
        }
        
        // 使用 LeadingMarginSpan 只缩进第一行
        SpannableString spannableString = new SpannableString(text);
        LeadingMarginSpan.Standard leadingMarginSpan = new LeadingMarginSpan.Standard(indentPx, 0);
        spannableString.setSpan(leadingMarginSpan, 0, text.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        
        // 保存光标位置
        int selectionStart = editTextInput.getSelectionStart();
        int selectionEnd = editTextInput.getSelectionEnd();
        
        // 设置文本
        editTextInput.setText(spannableString);
        
        // 恢复光标位置
        if (selectionStart >= 0 && selectionEnd >= 0 && selectionStart <= text.length() && selectionEnd <= text.length()) {
            editTextInput.setSelection(selectionStart, selectionEnd);
        }
    }

    /**
     * 显示打印预览
     */
    private void showPrintPreview() {
        String text = editTextInput.getText().toString().trim();
        
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.toast_input_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        
        // 获取标签高度限制（标签模式）
        int labelLength = getCurrentLabelLength();
        int maxHeightMM = (labelLength > 0) ? (labelLength + 2) : 0;  // 标签模式下额外增加2mm沟槽高度
        
        // 生成预览 Bitmap（高度限制在 textToBitmap 内部处理）
        Bitmap previewBitmap = BitmapConverter.textToBitmap(
            text, 
            paperWidthMM,
            marginMM,
            lineSpacing,
            letterSpacingMM,
            textSizePx,
            firstLineIndentMM,
            maxHeightMM
        );
        
        // 创建对话框
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.preview_dialog_title);
        builder.setMessage(R.string.preview_dialog_message);
        
        // 创建自定义布局
        LinearLayout dialogLayout = new LinearLayout(this);
        dialogLayout.setOrientation(LinearLayout.VERTICAL);
        dialogLayout.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        
        // 创建 ScrollView 包裹 ImageView
        // 限制 ScrollView 的最大高度为屏幕高度的 60%
        int maxHeight = (int)(getResources().getDisplayMetrics().heightPixels * 0.6);
        ScrollView scrollView = new ScrollView(this);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            maxHeight
        );
        scrollView.setLayoutParams(scrollParams);
        
        // 创建 ImageView 显示预览
        ImageView imageView = new ImageView(this);
        
        // 添加边框（仅用于预览显示，不影响打印）
        Bitmap borderedBitmap = addPreviewBorder(previewBitmap, maxHeightMM);
        
        imageView.setImageBitmap(borderedBitmap);
        imageView.setAdjustViewBounds(false);
        imageView.setScaleType(ImageView.ScaleType.CENTER);  // 保持原始尺寸，不缩放
        
        // 设置 padding
        int padding = (int)(16 * getResources().getDisplayMetrics().density);
        imageView.setPadding(padding, padding, padding, padding);
        
        // 设置 ImageView 的布局参数
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        imageView.setLayoutParams(imageParams);
        
        scrollView.addView(imageView);
        dialogLayout.addView(scrollView);
        
        builder.setView(dialogLayout);
        
        // 确认打印按钮
        builder.setPositiveButton(R.string.btn_confirm_print, (dialog, which) -> {
            handlePrint();
        });
        
        // 取消按钮
        builder.setNegativeButton(R.string.btn_cancel, (dialog, which) -> {
            dialog.dismiss();
        });
        
        builder.show();
    }
    
    /**
     * 为预览 Bitmap 添加边框（仅用于预览显示，不影响打印）
     * @param contentBitmap 内容 Bitmap（已减去边距的内容区域）
     * @param maxHeightMM 标签高度限制（毫米），0表示文本模式
     * @return 带边框的预览 Bitmap（文本模式直接返回原始 Bitmap）
     */
    private Bitmap addPreviewBorder(Bitmap contentBitmap, int maxHeightMM) {
        if (contentBitmap == null) {
            return null;
        }
        
        // 文本模式不需要边框，直接返回原始 Bitmap
        if (maxHeightMM <= 0) {
            return contentBitmap;
        }
        
        // 转换毫米为像素 (203 DPI: 1mm ≈ 8 像素)
        int paperWidthPx = paperWidthMM * 8;
        int marginPx = (int)(marginMM * 8);
        
        // 标签模式：计算完整标签高度
        int fullHeightPx = maxHeightMM * 8;
        
        // 创建带边框的 Bitmap（完整标签尺寸）
        Bitmap borderedBitmap = Bitmap.createBitmap(paperWidthPx, fullHeightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(borderedBitmap);
        
        // 白色背景
        canvas.drawColor(Color.WHITE);
        
        // 计算内容区域在完整标签中的位置
        int contentWidthPx = contentBitmap.getWidth();
        
        // 内容区域在完整标签中的起始位置
        int contentX = Math.max(0, (paperWidthPx - contentBitmap.getWidth()) / 2);
        int contentY = marginPx;
        
        // 绘制内容 Bitmap
        canvas.drawBitmap(contentBitmap, contentX, contentY, null);
        
        // 绘制边框（仅用于预览显示）
        Paint borderPaint = new Paint();
        borderPaint.setColor(Color.GRAY);  // 使用灰色边框，更明显但不突兀
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2);
        borderPaint.setAntiAlias(true);
        
        // 绘制矩形边框（完整标签尺寸）
        canvas.drawRect(1, 1, paperWidthPx - 1, fullHeightPx - 1, borderPaint);
        
        return borderedBitmap;
    }
    
    /**
     * 处理打印
     */
    private void handlePrint() {
        String text = editTextInput.getText().toString().trim();
        
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.toast_input_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!BluetoothManager.isConnected()) {
            Toast.makeText(this, R.string.toast_connect_printer_first, Toast.LENGTH_SHORT).show();
            return;
        }

        // 获取标签高度限制（标签模式）
        int labelLength = getCurrentLabelLength();
        int maxHeightMM = (labelLength > 0) ? (labelLength + 2) : 0;  // 标签模式下额外增加2mm沟槽高度

        btnPrint.setEnabled(false);
        btnPrint.setText(R.string.btn_printing);

        // 使用新的参数化 Bitmap 打印方式（高度限制在 textToBitmap 内部处理）
        BitmapPrinterHelper.printText(
            this, 
            text, 
            paperWidthMM,
            marginMM,
            lineSpacing,
            letterSpacingMM,
            textSizePx,
            firstLineIndentMM,
            maxHeightMM,
            new BitmapPrinterHelper.PrintCallback() {
                @Override
                public void onSuccess() {
                    runOnUiThread(() -> {
                        Toast.makeText(TextPrintActivity.this, R.string.toast_print_success, Toast.LENGTH_SHORT).show();
                        btnPrint.setEnabled(true);
                        btnPrint.setText(R.string.btn_print);
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        Toast.makeText(TextPrintActivity.this, getString(R.string.toast_print_failed) + ": " + error, Toast.LENGTH_LONG).show();
                        btnPrint.setEnabled(true);
                        btnPrint.setText(R.string.btn_print);
                    });
                }
            }
        );
    }
    
    /**
     * 设置打印模式 Spinner
     */
    private void setupPrintModeSpinner() {
        String[] modes = {
            getString(R.string.print_mode_text),
            getString(R.string.print_mode_label_30),
            getString(R.string.print_mode_label_50),
            getString(R.string.print_mode_label_60),
            getString(R.string.print_mode_custom)
        };
        
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPrintMode.setAdapter(adapter);
        
        spinnerPrintMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                handlePrintModeChange(position);
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }
    
    /**
     * 处理打印模式变化
     */
    private void handlePrintModeChange(int position) {
        if (position == MODE_CUSTOM) {
            showCustomLengthDialog();
        } else {
            currentPrintMode = position;
            // 切换模式时重置宽度和边距为对应模式的默认值
            applyDefaultValuesForMode(currentPrintMode);
            saveSettings();
            switchToParam(currentParamType);
        }
    }
    
    /**
     * 显示自定义长度对话框
     */
    private void showCustomLengthDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.dialog_custom_label_title);
        
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_custom_label_length, null);
        EditText editLength = dialogView.findViewById(R.id.edit_label_length);
        editLength.setText(String.valueOf(customLabelLength));
        
        builder.setView(dialogView);
        
        builder.setPositiveButton(R.string.dialog_confirm, (dialog, which) -> {
            String lengthStr = editLength.getText().toString().trim();
            if (!lengthStr.isEmpty()) {
                int length = Integer.parseInt(lengthStr);
                if (length >= 30) {
                    customLabelLength = length;
                    currentPrintMode = MODE_CUSTOM;
                    // 切换模式时重置宽度和边距为对应模式的默认值
                    applyDefaultValuesForMode(currentPrintMode);
                    updateSpinnerForCustomMode();
                    saveSettings();
                } else {
                    Toast.makeText(this, R.string.toast_label_length_invalid, Toast.LENGTH_SHORT).show();
                    spinnerPrintMode.setSelection(currentPrintMode);
                }
            } else {
                spinnerPrintMode.setSelection(currentPrintMode);
            }
        });
        
        builder.setNegativeButton(R.string.btn_cancel, (dialog, which) -> {
            spinnerPrintMode.setSelection(currentPrintMode);
        });
        
        builder.setOnCancelListener(dialog -> {
            spinnerPrintMode.setSelection(currentPrintMode);
        });
        
        builder.show();
    }
    
    /**
     * 更新 Spinner 显示自定义模式
     */
    private void updateSpinnerForCustomMode() {
        String[] modes = {
            getString(R.string.print_mode_text),
            getString(R.string.print_mode_label_30),
            getString(R.string.print_mode_label_50),
            getString(R.string.print_mode_label_60),
            getString(R.string.print_mode_label_custom, customLabelLength)
        };
        
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPrintMode.setAdapter(adapter);
        spinnerPrintMode.setSelection(MODE_CUSTOM);
    }
    
    /**
     * 获取当前标签长度（mm）
     * @return 标签长度，如果是文本模式返回 -1
     */
    private int getCurrentLabelLength() {
        switch (currentPrintMode) {
            case MODE_TEXT:
                return -1;
            case MODE_LABEL_30:
                return 30;
            case MODE_LABEL_50:
                return 50;
            case MODE_LABEL_60:
                return 60;
            case MODE_CUSTOM:
                return customLabelLength;
            default:
                return -1;
        }
    }
    
    /**
     * 保存设置
     */
    private void saveSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_PRINT_MODE, currentPrintMode);
        editor.putInt(KEY_CUSTOM_LENGTH, customLabelLength);
        editor.apply();
    }
    
    /**
     * 加载设置
     */
    private void loadSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        currentPrintMode = prefs.getInt(KEY_PRINT_MODE, MODE_TEXT);
        customLabelLength = prefs.getInt(KEY_CUSTOM_LENGTH, 30);
        
        // 根据加载的模式设置默认宽度和边距
        applyDefaultValuesForMode(currentPrintMode);
        
        // 如果是自定义模式，更新 Spinner 显示
        if (currentPrintMode == MODE_CUSTOM) {
            updateSpinnerForCustomMode();
        } else {
            spinnerPrintMode.setSelection(currentPrintMode);
        }
    }
    
    /**
     * 根据打印模式应用默认的宽度和边距值
     */
    private void applyDefaultValuesForMode(int mode) {
        if (mode == MODE_TEXT) {
            paperWidthMM = 55;
            marginMM = 3.5f;
        } else {
            paperWidthMM = 50;
            marginMM = 3.5f;
        }
        
        // 更新UI显示
        btnParamWidth.setText(getString(R.string.param_width) + "\n" + paperWidthMM + "mm");
        btnParamMargin.setText(getString(R.string.param_margin) + "\n" + marginMM + "mm");
        
        // 更新编辑框
        updateEditTextWidth();
        updateEditTextMargin();
        
        // 如果当前选中的是宽度或边距参数，更新SeekBar
        if (currentParamType == ParamType.WIDTH) {
            seekBarParam.setProgress(paperWidthMM);
        } else if (currentParamType == ParamType.MARGIN) {
            seekBarParam.setProgress((int)(marginMM * 2));
        }
    }
}
