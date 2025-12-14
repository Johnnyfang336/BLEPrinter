package com.bleprint.printer.native_app;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.bleprint.printer.native_app.utils.BluetoothManager;
import com.bleprint.printer.native_app.utils.BitmapPrinterHelper;
import com.bleprint.printer.native_app.utils.PrinterHelper;

public class BarcodePrintActivity extends AppCompatActivity {

    private LinearLayout btnTypeQr, btnTypeCode128;
    private GridLayout gridQrFormats, gridBarcodeFormats;
    private Button btnFormatQrCode, btnFormatDataMatrix, btnFormatPdf417, btnFormatAztec;
    private Button btnFormatCode128, btnFormatCode39, btnFormatEan13, btnFormatUpca;
    private EditText editBarcodeContent;
    private ImageView imageBarcodePreview;
    private TextView textPreviewEmpty;
    private MaterialButton btnPrint;
    
    private SeekBar seekbarWidth;
    private TextView tvCurrentWidth;
    
    private String currentType = "qr";
    private String currentFormat = "qr_code"; // 默认格式

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_barcode_print);

        initViews();
        setupListeners();
    }

    private void initViews() {
        btnTypeQr = findViewById(R.id.btn_type_qr);
        btnTypeCode128 = findViewById(R.id.btn_type_code128);
        
        // Format grids
        gridQrFormats = findViewById(R.id.grid_qr_formats);
        gridBarcodeFormats = findViewById(R.id.grid_barcode_formats);
        
        // QR format buttons
        btnFormatQrCode = findViewById(R.id.btn_format_qr_code);
        btnFormatDataMatrix = findViewById(R.id.btn_format_data_matrix);
        btnFormatPdf417 = findViewById(R.id.btn_format_pdf417);
        btnFormatAztec = findViewById(R.id.btn_format_aztec);
        
        // Barcode format buttons
        btnFormatCode128 = findViewById(R.id.btn_format_code128);
        btnFormatCode39 = findViewById(R.id.btn_format_code39);
        btnFormatEan13 = findViewById(R.id.btn_format_ean13);
        btnFormatUpca = findViewById(R.id.btn_format_upca);
        
        editBarcodeContent = findViewById(R.id.edit_barcode_content);
        imageBarcodePreview = findViewById(R.id.image_barcode_preview);
        textPreviewEmpty = findViewById(R.id.text_preview_empty);
        btnPrint = findViewById(R.id.btn_print);
        seekbarWidth = findViewById(R.id.seekbar_width);
        tvCurrentWidth = findViewById(R.id.tv_current_width_value);

        if (tvCurrentWidth != null) {
            int initWidth = (seekbarWidth != null) ? seekbarWidth.getProgress() : 48;
            tvCurrentWidth.setText(initWidth + "mm");
        }

        updateTypeSelection("qr");
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        btnTypeQr.setOnClickListener(v -> updateTypeSelection("qr"));
        btnTypeCode128.setOnClickListener(v -> updateTypeSelection("code128"));

        // QR format buttons
        btnFormatQrCode.setOnClickListener(v -> updateFormatSelection("qr_code"));
        btnFormatDataMatrix.setOnClickListener(v -> updateFormatSelection("data_matrix"));
        btnFormatPdf417.setOnClickListener(v -> updateFormatSelection("pdf417"));
        btnFormatAztec.setOnClickListener(v -> updateFormatSelection("aztec"));

        // Barcode format buttons
        btnFormatCode128.setOnClickListener(v -> updateFormatSelection("code128"));
        btnFormatCode39.setOnClickListener(v -> updateFormatSelection("code39"));
        btnFormatEan13.setOnClickListener(v -> updateFormatSelection("ean13"));
        btnFormatUpca.setOnClickListener(v -> updateFormatSelection("upca"));

        editBarcodeContent.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePreview(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnPrint.setOnClickListener(v -> handlePrint());

        if (seekbarWidth != null) {
            seekbarWidth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    updatePreview(editBarcodeContent.getText().toString());
                    if (tvCurrentWidth != null) {
                        tvCurrentWidth.setText(progress + "mm");
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    private void updateTypeSelection(String type) {
        currentType = type;

        if ("qr".equals(type)) {
            btnTypeQr.setBackgroundResource(R.drawable.bg_icon_red);
            btnTypeCode128.setBackgroundResource(R.drawable.bg_card);
            editBarcodeContent.setHint(R.string.barcode_input_hint_url);
            
            // Show QR formats, hide barcode formats
            gridQrFormats.setVisibility(View.VISIBLE);
            gridBarcodeFormats.setVisibility(View.GONE);
            
            // Reset to default QR format
            currentFormat = "qr_code";
            updateFormatSelection("qr_code");
        } else {
            btnTypeQr.setBackgroundResource(R.drawable.bg_card);
            btnTypeCode128.setBackgroundResource(R.drawable.bg_icon_red);
            // 根据当前选择的格式显示不同的提示
            updateInputHint();
            
            // Show barcode formats, hide QR formats
            gridQrFormats.setVisibility(View.GONE);
            gridBarcodeFormats.setVisibility(View.VISIBLE);
            
            // Reset to default barcode format
            currentFormat = "code128";
            updateFormatSelection("code128");
        }

        updatePreview(editBarcodeContent.getText().toString());
    }

    private void updateFormatSelection(String format) {
        currentFormat = format;

        if ("qr".equals(currentType)) {
            // Update QR format buttons
            updateButtonState(btnFormatQrCode, "qr_code".equals(format));
            updateButtonState(btnFormatDataMatrix, "data_matrix".equals(format));
            updateButtonState(btnFormatPdf417, "pdf417".equals(format));
            updateButtonState(btnFormatAztec, "aztec".equals(format));
        } else {
            // Update barcode format buttons
            updateButtonState(btnFormatCode128, "code128".equals(format));
            updateButtonState(btnFormatCode39, "code39".equals(format));
            updateButtonState(btnFormatEan13, "ean13".equals(format));
            updateButtonState(btnFormatUpca, "upca".equals(format));
            
            // Update input hint based on format
            updateInputHint();
        }

        updatePreview(editBarcodeContent.getText().toString());
    }

    /**
     * 根据当前选择的格式更新输入提示
     */
    private void updateInputHint() {
        if ("qr".equals(currentType)) {
            return; // 二维码不需要更新提示
        }
        
        switch (currentFormat) {
            case "ean13":
                editBarcodeContent.setHint(R.string.barcode_input_hint_ean13);
                break;
            case "upca":
                editBarcodeContent.setHint(R.string.barcode_input_hint_upca);
                break;
            default:
                editBarcodeContent.setHint(R.string.barcode_input_hint_code);
                break;
        }
    }

    private void updateButtonState(Button button, boolean selected) {
        if (selected) {
            button.setBackgroundResource(R.drawable.bg_param_button_selected);
            button.setTextColor(ContextCompat.getColor(this, R.color.blue_600));
            button.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            button.setBackgroundResource(R.drawable.bg_param_button_normal);
            button.setTextColor(ContextCompat.getColor(this, R.color.slate_600));
            button.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private void updatePreview(String content) {
        if (content.isEmpty()) {
            imageBarcodePreview.setVisibility(View.GONE);
            textPreviewEmpty.setVisibility(View.VISIBLE);
            return;
        }

        try {
            BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
            Bitmap bitmap;
            BarcodeFormat format = getBarcodeFormat(currentFormat);

            if (format == null) {
                imageBarcodePreview.setVisibility(View.GONE);
                textPreviewEmpty.setVisibility(View.VISIBLE);
                return;
            }

            // 验证输入格式
            String validatedContent = validateAndPrepareContent(content, format);
            if (validatedContent == null) {
                // 输入格式不正确，显示错误提示
                imageBarcodePreview.setVisibility(View.GONE);
                textPreviewEmpty.setVisibility(View.VISIBLE);
                String errorMsg = getFormatErrorMessage(format);
                textPreviewEmpty.setText(errorMsg);
                return;
            }

            int targetWidthPx = getContentWidthPx();
            if (targetWidthPx < 8) {
                imageBarcodePreview.setVisibility(View.GONE);
                textPreviewEmpty.setVisibility(View.VISIBLE);
                return;
            }
            if (is2DCode(format)) {
                bitmap = barcodeEncoder.encodeBitmap(validatedContent, format, targetWidthPx, targetWidthPx);
            } else {
                int targetHeightPx = Math.max(50, Math.round(targetWidthPx / 3f));
                bitmap = barcodeEncoder.encodeBitmap(validatedContent, format, targetWidthPx, targetHeightPx);
            }

            imageBarcodePreview.setImageBitmap(bitmap);
            imageBarcodePreview.setVisibility(View.VISIBLE);
            textPreviewEmpty.setVisibility(View.GONE);
            textPreviewEmpty.setText(R.string.barcode_preview_empty); // 恢复默认提示
        } catch (WriterException e) {
            imageBarcodePreview.setVisibility(View.GONE);
            textPreviewEmpty.setVisibility(View.VISIBLE);
            textPreviewEmpty.setText(getString(R.string.error_barcode_generation_failed) + e.getMessage());
        } catch (Exception e) {
            imageBarcodePreview.setVisibility(View.GONE);
            textPreviewEmpty.setVisibility(View.VISIBLE);
            textPreviewEmpty.setText(getString(R.string.error_barcode_generation_failed) + e.getMessage());
        }
    }

    private int getContentWidthPx() {
        int widthMM;
        if (seekbarWidth != null) {
            widthMM = seekbarWidth.getProgress();
        } else {
            widthMM = 48;
        }
        int contentMM = Math.max(0, widthMM - 7);
        int px = contentMM * 8;
        px = Math.max(8, px - (px % 8));
        return px;
    }

    /**
     * 验证并准备条码内容
     * @param content 原始内容
     * @param format 条码格式
     * @return 验证后的内容，如果格式不正确返回 null
     */
    private String validateAndPrepareContent(String content, BarcodeFormat format) {
        if (content == null || content.isEmpty()) {
            return null;
        }

        // 移除所有空格和特殊字符，只保留数字
        String cleaned = content.replaceAll("[^0-9]", "");

        switch (format) {
            case EAN_13:
                // EAN-13 需要12位数字（会自动计算第13位校验位）
                // 如果输入13位，检查校验位是否正确；如果输入12位，使用前12位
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
                // 如果输入12位，检查校验位是否正确；如果输入11位，使用前11位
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
     * 获取格式错误提示信息
     */
    private String getFormatErrorMessage(BarcodeFormat format) {
        switch (format) {
            case EAN_13:
                return getString(R.string.error_ean13_format);
            case UPC_A:
                return getString(R.string.error_upca_format);
            default:
                return getString(R.string.error_barcode_generation_failed);
        }
    }

    private BarcodeFormat getBarcodeFormat(String format) {
        switch (format) {
            case "qr_code":
                return BarcodeFormat.QR_CODE;
            case "data_matrix":
                return BarcodeFormat.DATA_MATRIX;
            case "pdf417":
                return BarcodeFormat.PDF_417;
            case "aztec":
                return BarcodeFormat.AZTEC;
            case "code128":
                return BarcodeFormat.CODE_128;
            case "code39":
                return BarcodeFormat.CODE_39;
            case "ean13":
                return BarcodeFormat.EAN_13;
            case "upca":
                return BarcodeFormat.UPC_A;
            default:
                return null;
        }
    }

    private boolean is2DCode(BarcodeFormat format) {
        return format == BarcodeFormat.QR_CODE ||
               format == BarcodeFormat.DATA_MATRIX ||
               format == BarcodeFormat.PDF_417 ||
               format == BarcodeFormat.AZTEC;
    }

    private void handlePrint() {
        String content = editBarcodeContent.getText().toString().trim();
        
        if (content.isEmpty()) {
            Toast.makeText(this, R.string.toast_input_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!BluetoothManager.isConnected()) {
            Toast.makeText(this, R.string.toast_connect_printer_first, Toast.LENGTH_SHORT).show();
            return;
        }

        // 验证输入格式
        BarcodeFormat format = getBarcodeFormat(currentFormat);
        if (format != null) {
            String validatedContent = validateAndPrepareContent(content, format);
            if (validatedContent == null) {
                Toast.makeText(this, getFormatErrorMessage(format), Toast.LENGTH_LONG).show();
                return;
            }
            content = validatedContent;
        }

        btnPrint.setEnabled(false);
        btnPrint.setText(R.string.btn_printing);

        // 使用当前选择的格式进行打印
        printBarcode(content, currentFormat);
    }

    /**
     * 打印条码（支持所有格式）
     */
    private void printBarcode(String content, String format) {
        BarcodeFormat fmt = getBarcodeFormat(format);
        Bitmap bitmap;
        int targetWidthPx = getContentWidthPx();
        if (fmt != null) {
            if (is2DCode(fmt)) {
                bitmap = com.bleprint.printer.native_app.utils.BitmapConverter.code2DToBitmap(content, fmt, targetWidthPx);
            } else {
                bitmap = com.bleprint.printer.native_app.utils.BitmapConverter.barcodeToBitmap(content, fmt, targetWidthPx);
            }
        } else {
            bitmap = null;
        }

        if (bitmap == null) {
            runOnUiThread(() -> {
                Toast.makeText(BarcodePrintActivity.this, R.string.error_barcode_generation_failed, Toast.LENGTH_LONG).show();
                btnPrint.setEnabled(true);
                btnPrint.setText(R.string.btn_print_barcode);
            });
            return;
        }

        com.bleprint.printer.native_app.utils.BitmapPrinterHelper.printBitmap(this, bitmap, "R", false, new BitmapPrinterHelper.PrintCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    Toast.makeText(BarcodePrintActivity.this, R.string.toast_print_success, Toast.LENGTH_SHORT).show();
                    btnPrint.setEnabled(true);
                    btnPrint.setText(R.string.btn_print_barcode);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    Toast.makeText(BarcodePrintActivity.this, getString(R.string.toast_print_failed) + ": " + error, Toast.LENGTH_LONG).show();
                    btnPrint.setEnabled(true);
                    btnPrint.setText(R.string.btn_print_barcode);
                });
            }
        });
    }
}
