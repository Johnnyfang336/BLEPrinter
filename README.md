# BLEPRINT

A native Android application for printing via Bluetooth ESC/POS thermal printers.

## Features

- **Text & Label Printing**: Print text with customizable formatting (width, margin, line spacing, letter spacing, text size, first line indent)
- **Image Printing**: Print images from device storage
- **Barcode & QR Code**: Generate and print various barcode formats:
  - QR Code, Data Matrix, PDF417, Aztec
  - Code 128, Code 39, EAN-13, UPC-A
- **Print Density Control**: Adjustable print density (light, normal, dark) with fine-tuning
- **Bluetooth Connectivity**: Easy Bluetooth printer pairing and connection

## Requirements

- Android 10 (API 29) or higher
- Bluetooth-enabled device
- ESC/POS compatible thermal printer

## Build

1. Clone the repository
2. Open the project in Android Studio
3. Sync Gradle dependencies
4. Build and run on your device

## Usage

1. Launch the app and grant Bluetooth permissions
2. Tap "Connect" to select and pair with your Bluetooth printer
3. Choose a print mode:
   - **Text or Label**: For text documents and price labels
   - **Image**: For photos and illustrations
   - **Barcode**: For generating and printing barcodes/QR codes
4. Configure print settings and print

## Technical Details

- **Language**: Java
- **Min SDK**: 29 (Android 10)
- **Target SDK**: 34 (Android 14)
- **Print Protocol**: ESC/POS
- **Dependencies**:
  - ESC/POS Printer Library (included)
  - ZXing (barcode generation)
  - Glide (image loading)



