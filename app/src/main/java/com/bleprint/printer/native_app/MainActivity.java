package com.bleprint.printer.native_app;

import android.Manifest;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.dantsu.escposprinter.EscPosPrinterCommands;
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection;
import com.dantsu.escposprinter.connection.bluetooth.BluetoothPrintersConnections;
import com.dantsu.escposprinter.exceptions.EscPosConnectionException;
import com.bleprint.printer.native_app.utils.BluetoothManager;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_BLUETOOTH = 1;
    private static final int PERMISSION_BLUETOOTH_ADMIN = 2;
    private static final int PERMISSION_BLUETOOTH_CONNECT = 3;
    private static final int PERMISSION_BLUETOOTH_SCAN = 4;
    private static final int PERMISSION_FINE_LOCATION = 5;
    private static final int REQUEST_ENABLE_BLUETOOTH = 200;
    
    private static final int ANDROID_12 = 31; // Android 12 API Level

    private LinearLayout btnBluetooth;
    private ImageView bluetoothIcon;
    private TextView bluetoothText;
    
    private BluetoothConnection selectedPrinter;
    private BluetoothManager.OnBluetoothPermissionsGranted permissionCallback;
    
    // 浓度设置相关
    private Button btnDensityLight, btnDensityNormal, btnDensityDark;
    private SeekBar seekBarDensity;
    private TextView tvDensityCurrent;
    
    // 浓度档位
    private static final int DENSITY_LIGHT = 0;    // 淡：基础值3
    private static final int DENSITY_NORMAL = 1;   // 标准：基础值5
    private static final int DENSITY_DARK = 2;     // 深：基础值7
    
    private int currentDensityPreset = DENSITY_NORMAL;  // 当前预设档位
    private int densityAdjustment = 0;  // 微调值 (-2 到 +2)
    
    // SharedPreferences
    private static final String PREFS_NAME = "PrinterSettings";
    private static final String KEY_DENSITY_PRESET = "density_preset";
    private static final String KEY_DENSITY_ADJUSTMENT = "density_adjustment";
    
    public static final String KEY_CURRENT_DENSITY = "current_density_value";  // 给其他Activity使用

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupListeners();
        loadDensitySettings();
    }

    private void initViews() {
        btnBluetooth = findViewById(R.id.btn_bluetooth);
        bluetoothIcon = findViewById(R.id.bluetooth_icon);
        bluetoothText = findViewById(R.id.bluetooth_text);
        
        // 浓度设置控件
        btnDensityLight = findViewById(R.id.btn_density_light);
        btnDensityNormal = findViewById(R.id.btn_density_normal);
        btnDensityDark = findViewById(R.id.btn_density_dark);
        seekBarDensity = findViewById(R.id.seekbar_density);
        tvDensityCurrent = findViewById(R.id.tv_density_current);
    }

    private void setupListeners() {
        // Bluetooth button
        btnBluetooth.setOnClickListener(v -> showBluetoothDialog());

        // Menu cards
        findViewById(R.id.card_text_print).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, TextPrintActivity.class));
        });

        findViewById(R.id.card_image_print).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, ImagePrintActivity.class));
        });

        findViewById(R.id.card_barcode_print).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, BarcodePrintActivity.class));
        });
        
        // 浓度预设按钮
        btnDensityLight.setOnClickListener(v -> setDensityPreset(DENSITY_LIGHT));
        btnDensityNormal.setOnClickListener(v -> setDensityPreset(DENSITY_NORMAL));
        btnDensityDark.setOnClickListener(v -> setDensityPreset(DENSITY_DARK));
        
        // 浓度微调滑块
        seekBarDensity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    densityAdjustment = progress - 2;  // 0-4 映射到 -2 到 +2
                    updateDensityDisplay();
                    saveDensitySettings();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void showBluetoothDialog() {
        checkBluetoothPermissions(() -> {
            try {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                if (adapter != null && !adapter.isEnabled()) {
                    new AlertDialog.Builder(this)
                        .setTitle(R.string.bluetooth_disabled_title)
                        .setMessage(R.string.bluetooth_disabled_message)
                        .setPositiveButton(R.string.bluetooth_enable, (dialog, which) -> {
                            Intent intent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
                            startActivityForResult(intent, REQUEST_ENABLE_BLUETOOTH);
                        })
                        .setNegativeButton(R.string.btn_cancel, null)
                        .show();
                    return;
                }
                BluetoothConnection[] bluetoothDevicesList = new BluetoothPrintersConnections().getList();

            if (bluetoothDevicesList == null || bluetoothDevicesList.length == 0) {
                Toast.makeText(this, R.string.bluetooth_no_devices, Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
                startActivity(intent);
                return;
            }

            String[] deviceNames = new String[bluetoothDevicesList.length];
            for (int i = 0; i < bluetoothDevicesList.length; i++) {
                String name = bluetoothDevicesList[i].getDevice().getName();
                deviceNames[i] = name != null && !name.isEmpty() ? name : getString(R.string.device_unnamed);
            }

            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle(R.string.bluetooth_select_title);
            builder.setItems(deviceNames, (dialog, which) -> {
                BluetoothConnection printer = bluetoothDevicesList[which];
                Toast.makeText(this, getString(R.string.bluetooth_connect), Toast.LENGTH_SHORT).show();
                new Thread(() -> initPrinterConnection(printer, deviceNames[which])).start();
            });
            builder.show();
            } catch (SecurityException e) {
                // 权限不足
                Toast.makeText(this, R.string.bluetooth_permission_required, Toast.LENGTH_LONG).show();
                // 重新请求权限
                requestAllBluetoothPermissions();
            } catch (Exception e) {
                // 其他错误
                Toast.makeText(this, getString(R.string.error_bluetooth) + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void initPrinterConnection(BluetoothConnection printer, String deviceName) {
        try {
            printer.connect();
            printer.write(EscPosPrinterCommands.RESET_PRINTER);
            printer.send();
            Thread.sleep(150);
            BluetoothManager.setCurrentPrinter(printer);
            selectedPrinter = printer;
            runOnUiThread(() -> {
                String displayName = (deviceName != null && !deviceName.isEmpty()) ? deviceName : getString(R.string.bluetooth_connected);
                updateBluetoothUI(true, displayName);
                Toast.makeText(this, getString(R.string.bluetooth_connected) + ": " + displayName, Toast.LENGTH_SHORT).show();
            });
        } catch (EscPosConnectionException e) {
            printer.disconnect();
            runOnUiThread(() -> {
                updateBluetoothUI(false, null);
                String message = getString(R.string.error_bluetooth) + e.getMessage();
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void updateBluetoothUI(boolean connected, String deviceName) {
        if (connected) {
            String displayName = deviceName;
            if (displayName == null || displayName.isEmpty()) {
                displayName = getString(R.string.bluetooth_connected);
            }
            btnBluetooth.setBackgroundResource(R.drawable.bg_bluetooth_connected);
            bluetoothIcon.setColorFilter(getColor(R.color.emerald_600));
            bluetoothText.setTextColor(getColor(R.color.emerald_600));
            bluetoothText.setText(displayName.length() > 8 ? displayName.substring(0, 8) + "..." : displayName);
        } else {
            btnBluetooth.setBackgroundResource(R.drawable.bg_bluetooth_disconnected);
            bluetoothIcon.setColorFilter(getColor(R.color.slate_600));
            bluetoothText.setTextColor(getColor(R.color.slate_600));
            bluetoothText.setText(R.string.bluetooth_connect);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_BLUETOOTH) {
            // 检查所有权限是否都被授予
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            
            if (allGranted) {
                // 所有权限都授予了，执行回调
                if (permissionCallback != null) {
                    permissionCallback.onPermissionsGranted();
                    permissionCallback = null;
                }
            } else {
                // 有权限被拒绝
                permissionCallback = null; // 清除回调
                
                // 检查是否永久拒绝（用户勾选了"不再询问"）
                boolean permanentlyDenied = false;
                for (String permission : permissions) {
                    if (!ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                        permanentlyDenied = true;
                        break;
                    }
                }
                
                if (permanentlyDenied) {
                    // 永久拒绝，引导用户去设置页面
                    new AlertDialog.Builder(this)
                        .setTitle(R.string.permission_denied_title)
                        .setMessage(R.string.permission_denied_message)
                        .setPositiveButton(R.string.permission_denied_settings, (dialog, which) -> {
                            // 打开应用设置页面
                            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        })
                        .setNegativeButton(R.string.permission_denied_cancel, null)
                        .show();
                } else {
                    // 临时拒绝
                    Toast.makeText(this, R.string.permission_required_for_printer, Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ENABLE_BLUETOOTH) {
            if (resultCode == RESULT_OK) {
                showBluetoothDialog();
            } else {
                Toast.makeText(this, R.string.bluetooth_enable_cancelled, Toast.LENGTH_SHORT).show();
            }
        }
    }


    /**
     * 检查是否拥有所有必要的蓝牙权限
     */
    private boolean hasAllBluetoothPermissions() {
        if (android.os.Build.VERSION.SDK_INT >= ANDROID_12) {
            // Android 12+ 需要新的蓝牙权限
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        } else {
            // Android 11 及以下需要传统蓝牙权限
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            
            // Android 10-11 需要位置权限来扫描蓝牙设备
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        
        return true;
    }

    /**
     * 一次性请求所有蓝牙相关权限
     */
    private void requestAllBluetoothPermissions() {
        String[] permissions;
        
        if (android.os.Build.VERSION.SDK_INT >= ANDROID_12) {
            // Android 12+ 需要新的蓝牙权限
            permissions = new String[]{
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            };
        } else {
            // Android 11 及以下使用传统蓝牙权限
            permissions = new String[]{
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            };
        }
        
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_BLUETOOTH);
    }

    private void checkBluetoothPermissions(BluetoothManager.OnBluetoothPermissionsGranted callback) {
        this.permissionCallback = callback;

        // 检查是否已有所有权限
        if (hasAllBluetoothPermissions()) {
            callback.onPermissionsGranted();
            return;
        }

        // 没有权限，显示说明对话框后请求
        showPermissionRationaleAndRequest();
    }
    
    private void showPermissionRationaleAndRequest() {
        // 检查是否应该显示权限说明（根据 Android 版本检查不同权限）
        boolean shouldShowRationale;
        
        if (android.os.Build.VERSION.SDK_INT >= ANDROID_12) {
            // Android 12+ 检查新蓝牙权限
            shouldShowRationale = 
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.BLUETOOTH_CONNECT) ||
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.BLUETOOTH_SCAN);
        } else {
            // Android 11 及以下检查传统权限
            shouldShowRationale = 
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.BLUETOOTH) ||
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.BLUETOOTH_ADMIN) ||
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION);
        }
        
        if (shouldShowRationale) {
            // 用户之前拒绝过，显示说明对话框
            new AlertDialog.Builder(this)
                .setTitle(R.string.permission_bluetooth_title)
                .setMessage(R.string.permission_bluetooth_message)
                .setPositiveButton(R.string.permission_grant, (dialog, which) -> {
                    requestAllBluetoothPermissions();
                })
                .setNegativeButton(R.string.permission_later, (dialog, which) -> {
                    Toast.makeText(this, R.string.permission_required_for_printer, Toast.LENGTH_LONG).show();
                })
                .setCancelable(false)
                .show();
        } else {
            // 第一次请求权限，直接请求
            requestAllBluetoothPermissions();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 检查是否有已选择的打印机
        if (BluetoothManager.getCurrentPrinter() != null) {
            try {
                String name = BluetoothManager.getCurrentPrinter().getDevice().getName();
                updateBluetoothUI(true, name);
            } catch (SecurityException e) {
                // 权限不足，但不清除打印机连接，只更新UI显示为已连接
                updateBluetoothUI(true, getString(R.string.status_connected));
            }
        } else {
            updateBluetoothUI(false, null);
        }
    }
    
    /**
     * 设置浓度预设档位
     */
    private void setDensityPreset(int preset) {
        currentDensityPreset = preset;
        updateDensityButtonStates();
        updateDensityDisplay();
        saveDensitySettings();
    }
    
    /**
     * 更新浓度按钮状态
     */
    private void updateDensityButtonStates() {
        // 重置所有按钮
        resetDensityButtonStyle(btnDensityLight);
        resetDensityButtonStyle(btnDensityNormal);
        resetDensityButtonStyle(btnDensityDark);
        
        // 高亮选中的按钮
        Button selectedButton = null;
        switch (currentDensityPreset) {
            case DENSITY_LIGHT:
                selectedButton = btnDensityLight;
                break;
            case DENSITY_NORMAL:
                selectedButton = btnDensityNormal;
                break;
            case DENSITY_DARK:
                selectedButton = btnDensityDark;
                break;
        }
        
        if (selectedButton != null) {
            highlightDensityButtonStyle(selectedButton);
        }
    }
    
    private void resetDensityButtonStyle(Button button) {
        button.setBackgroundResource(R.drawable.bg_param_button_normal);
        button.setTextColor(getColor(R.color.slate_600));
        button.setTypeface(null, Typeface.NORMAL);
    }
    
    private void highlightDensityButtonStyle(Button button) {
        button.setBackgroundResource(R.drawable.bg_param_button_selected);
        button.setTextColor(getColor(R.color.blue_600));
        button.setTypeface(null, Typeface.BOLD);
    }
    
    /**
     * 更新浓度显示
     */
    private void updateDensityDisplay() {
        if (densityAdjustment == 0) {
            tvDensityCurrent.setText("0");
        } else if (densityAdjustment > 0) {
            tvDensityCurrent.setText("+" + densityAdjustment);
        } else {
            tvDensityCurrent.setText(String.valueOf(densityAdjustment));
        }
    }
    
    /**
     * 获取当前浓度值
     */
    public static int getCurrentDensityValue(SharedPreferences prefs) {
        int preset = prefs.getInt(KEY_DENSITY_PRESET, DENSITY_NORMAL);
        int adjustment = prefs.getInt(KEY_DENSITY_ADJUSTMENT, 0);
        
        // 基础值：淡=3, 标准=5, 深=7
        int baseValue;
        switch (preset) {
            case DENSITY_LIGHT:
                baseValue = 3;
                break;
            case DENSITY_NORMAL:
                baseValue = 5;
                break;
            case DENSITY_DARK:
                baseValue = 7;
                break;
            default:
                baseValue = 5;
        }
        
        // 加上微调值，限制在 1-8 范围内（部分打印机仅支持 0-8）
        int finalValue = baseValue + adjustment;
        return Math.max(1, Math.min(8, finalValue));
    }
    
    /**
     * 保存浓度设置
     */
    private void saveDensitySettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_DENSITY_PRESET, currentDensityPreset);
        editor.putInt(KEY_DENSITY_ADJUSTMENT, densityAdjustment);
        editor.putInt(KEY_CURRENT_DENSITY, getCurrentDensityValue(prefs));
        editor.apply();
    }
    
    /**
     * 加载浓度设置
     */
    private void loadDensitySettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        currentDensityPreset = prefs.getInt(KEY_DENSITY_PRESET, DENSITY_NORMAL);
        densityAdjustment = prefs.getInt(KEY_DENSITY_ADJUSTMENT, 0);
        
        // 更新UI
        seekBarDensity.setProgress(densityAdjustment + 2);  // -2 到 +2 映射到 0-4
        updateDensityButtonStates();
        updateDensityDisplay();
    }
}

