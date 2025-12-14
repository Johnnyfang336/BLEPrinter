package com.bleprint.printer.native_app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.material.button.MaterialButton;
import com.bleprint.printer.native_app.utils.BluetoothManager;
import com.bleprint.printer.native_app.utils.PrinterHelper;
import com.bleprint.printer.native_app.utils.BitmapPrinterHelper;
import com.dantsu.escposprinter.textparser.PrinterTextParserImg;
import com.dantsu.escposprinter.EscPosPrinter;

import java.io.IOException;

public class ImagePrintActivity extends AppCompatActivity {

    private static final int REQUEST_IMAGE_PICK = 1;
    private static final int PERMISSION_READ_STORAGE = 100;

    private LinearLayout emptyState;
    private ImageView imagePreview;
    private MaterialButton btnSelectImage, btnPrint;
    private SeekBar seekbarWidth;
    private TextView tvCurrentWidth;
    
    private Bitmap selectedBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_print);

        initViews();
        setupListeners();
    }

    private void initViews() {
        emptyState = findViewById(R.id.empty_state);
        imagePreview = findViewById(R.id.image_preview);
        btnSelectImage = findViewById(R.id.btn_select_image);
        btnPrint = findViewById(R.id.btn_print);
        seekbarWidth = findViewById(R.id.seekbar_width);
        tvCurrentWidth = findViewById(R.id.tv_current_width_value);
        if (tvCurrentWidth != null) {
            int initWidth = (seekbarWidth != null) ? seekbarWidth.getProgress() : 48;
            tvCurrentWidth.setText(initWidth + "mm");
        }
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        btnSelectImage.setOnClickListener(v -> checkStoragePermission());

        btnPrint.setOnClickListener(v -> handlePrint());

        if (seekbarWidth != null) {
            seekbarWidth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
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

    private void checkStoragePermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) 
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, 
                new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 
                PERMISSION_READ_STORAGE);
        } else {
            openImagePicker();
        }
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_IMAGE_PICK);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_READ_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openImagePicker();
            } else {
                Toast.makeText(this, R.string.error_storage_permission_required, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_IMAGE_PICK && resultCode == RESULT_OK && data != null) {
            Uri imageUri = data.getData();
            if (imageUri != null) {
                loadImage(imageUri);
            }
        }
    }

    private void loadImage(Uri uri) {
        Glide.with(this)
            .asBitmap()
            .load(uri)
            .into(new CustomTarget<Bitmap>() {
                @Override
                public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                    int targetWidth = 384;
                    int targetHeight = (int) Math.round(resource.getHeight() * (targetWidth / (float) resource.getWidth()));
                    Bitmap scaled = Bitmap.createScaledBitmap(resource, targetWidth, targetHeight, true);
                    selectedBitmap = scaled;
                    Bitmap preview = com.bleprint.printer.native_app.utils.BitmapPrinterHelper.buildEscposPreviewBitmap(ImagePrintActivity.this, scaled, true);
                    imagePreview.setImageBitmap(preview);
                    imagePreview.setVisibility(View.VISIBLE);
                    emptyState.setVisibility(View.GONE);
                    btnPrint.setEnabled(true);
                }

                @Override
                public void onLoadCleared(@Nullable Drawable placeholder) {
                }
            });
    }

    private void handlePrint() {
        if (selectedBitmap == null) {
            Toast.makeText(this, R.string.toast_no_image_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!BluetoothManager.isConnected()) {
            Toast.makeText(this, R.string.toast_connect_printer_first, Toast.LENGTH_SHORT).show();
            return;
        }

        btnPrint.setEnabled(false);
        btnPrint.setText(R.string.btn_printing);

        int targetWidth = getContentWidthPx();
        int targetHeight = (int) Math.round(selectedBitmap.getHeight() * (targetWidth / (float) selectedBitmap.getWidth()));
        Bitmap scaledForPrint = Bitmap.createScaledBitmap(selectedBitmap, targetWidth, targetHeight, true);

        BitmapPrinterHelper.printBitmap(ImagePrintActivity.this, scaledForPrint, "R", true, new BitmapPrinterHelper.PrintCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    Toast.makeText(ImagePrintActivity.this, R.string.toast_print_success, Toast.LENGTH_SHORT).show();
                    btnPrint.setEnabled(true);
                    btnPrint.setText(R.string.btn_print_image);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    Toast.makeText(ImagePrintActivity.this, getString(R.string.toast_print_failed) + ": " + error, Toast.LENGTH_LONG).show();
                    btnPrint.setEnabled(true);
                    btnPrint.setText(R.string.btn_print_image);
                });
            }
        });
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
        if (px > 384) px = 384;
        return px;
    }
}
