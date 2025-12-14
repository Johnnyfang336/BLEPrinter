package com.bleprint.printer.native_app.utils;

import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection;

public class BluetoothManager {
    
    private static BluetoothConnection currentPrinter;

    public interface OnBluetoothPermissionsGranted {
        void onPermissionsGranted();
    }

    public static BluetoothConnection getCurrentPrinter() {
        return currentPrinter;
    }

    public static void setCurrentPrinter(BluetoothConnection printer) {
        currentPrinter = printer;
    }

    public static boolean isConnected() {
        return currentPrinter != null;
    }
}


