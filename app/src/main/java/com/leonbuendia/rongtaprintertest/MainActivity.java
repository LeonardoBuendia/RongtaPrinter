package com.leonbuendia.rongtaprintertest;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    private Button btnFindPrinter, btnPrint;
    private TextView tvStatus;
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothDevice rongtaDevice;
    private static final UUID PRINTER_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize views
        btnFindPrinter = findViewById(R.id.btnFindPrinter);
        btnPrint = findViewById(R.id.btnPrint);
        tvStatus = findViewById(R.id.tvStatus);

        // Request Bluetooth permissions
        requestBluetoothPermissions();

        // Initialize Bluetooth
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        // Find Printer button click
        btnFindPrinter.setOnClickListener(v -> findRongtaPrinter());

        // Print button click
        btnPrint.setOnClickListener(v -> printHelloWorld());
    }

    private void requestBluetoothPermissions() {
        String[] permissions = {
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        };
        ActivityCompat.requestPermissions(this, permissions, 1);
    }

    private void findRongtaPrinter() {
        if (bluetoothAdapter == null) {
            showMessage("Bluetooth not supported on this device");
            tvStatus.setText("Status: Bluetooth not supported");
            return;
        }

        if (!bluetoothAdapter.isEnabled()) {
            showMessage("Please enable Bluetooth in Settings");
            tvStatus.setText("Status: Bluetooth is OFF");
            return;
        }

        // Check permissions
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            showMessage("Bluetooth permission needed");
            tvStatus.setText("Status: Permission denied");
            return;
        }

        tvStatus.setText("Status: Searching for printer...");

        // Get paired Bluetooth devices
        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();

        if (pairedDevices.size() == 0) {
            showMessage("No paired devices. Please pair Rongta printer in Bluetooth Settings first.");
            tvStatus.setText("Status: No paired devices found");
            return;
        }

        // Look for Rongta printer
        boolean found = false;
        for (BluetoothDevice device : pairedDevices) {
            String deviceName = device.getName();

            if (deviceName != null) {
                // Common Rongta printer names
                if (deviceName.toUpperCase().contains("RPP") ||
                        deviceName.toUpperCase().contains("RONGTA") ||
                        deviceName.toUpperCase().contains("INNER") ||
                        deviceName.toUpperCase().contains("PRINTER")) {

                    rongtaDevice = device;
                    found = true;
                    tvStatus.setText("Status: Found - " + deviceName);
                    btnPrint.setEnabled(true);
                    showMessage("Printer found: " + deviceName);
                    break;
                }
            }
        }

        if (!found) {
            showMessage("Rongta printer not found. Please pair it in Settings → Bluetooth");
            tvStatus.setText("Status: Printer not found");

            // Show all paired devices for debugging
            StringBuilder deviceList = new StringBuilder("Paired devices:\n");
            for (BluetoothDevice device : pairedDevices) {
                deviceList.append("- ").append(device.getName()).append("\n");
            }
            Toast.makeText(this, deviceList.toString(), Toast.LENGTH_LONG).show();
        }
    }

    private void printHelloWorld() {
        if (rongtaDevice == null) {
            showMessage("No printer connected. Click 'Find Printer' first.");
            return;
        }

        tvStatus.setText("Status: Connecting to printer...");

        // Run printing in background thread
        new Thread(() -> {
            BluetoothSocket socket = null;
            OutputStream outputStream = null;

            try {
                // Check permission
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {
                    runOnUiThread(() -> {
                        showMessage("Bluetooth permission needed");
                        tvStatus.setText("Status: Permission denied");
                    });
                    return;
                }

                // Connect to printer
                runOnUiThread(() -> tvStatus.setText("Status: Connecting..."));
                socket = rongtaDevice.createRfcommSocketToServiceRecord(PRINTER_UUID);
                socket.connect();

                if (!socket.isConnected()) {
                    runOnUiThread(() -> {
                        showMessage("Failed to connect to printer");
                        tvStatus.setText("Status: Connection failed");
                    });
                    return;
                }

                runOnUiThread(() -> tvStatus.setText("Status: Connected! Printing..."));

                // Get output stream
                outputStream = socket.getOutputStream();

                // ESC/POS Commands for printing
                byte[] initPrinter = {0x1B, 0x40}; // Initialize printer
                byte[] centerAlign = {0x1B, 0x61, 0x01}; // Center alignment
                byte[] largeText = {0x1D, 0x21, 0x11}; // Double size text
                byte[] normalText = {0x1D, 0x21, 0x00}; // Normal size
                String textLine1 = "INVOICE\n";
                String textLine2 = "PANADERIA GUATEMALTECA GLORIA\n";
                String textLine3 = "2896 Delta Fair Blvd, Antioch CA 94509!\n";
                byte[] feedLines = {0x1B, 0x64, 0x04}; // Feed 4 lines
                byte[] cutPaper = {0x1D, 0x56, 0x00}; // Cut paper (if supported)

                // Send commands to printer
                outputStream.write(initPrinter);
                Thread.sleep(100);

                outputStream.write(centerAlign);
                Thread.sleep(50);

                outputStream.write(largeText);
                Thread.sleep(50);

                outputStream.write(textLine1.getBytes());
                Thread.sleep(100);

                outputStream.write(normalText);
                Thread.sleep(50);

                outputStream.write(textLine2.getBytes());
                Thread.sleep(100);

                outputStream.write(textLine3.getBytes());
                Thread.sleep(100);

                outputStream.write(feedLines);
                Thread.sleep(100);

                // Try to cut (some printers don't support this)
                try {
                    outputStream.write(cutPaper);
                } catch (Exception e) {
                    // Ignore if cut not supported
                }

                outputStream.flush();
                Thread.sleep(500);

                // Success!
                runOnUiThread(() -> {
                    showMessage("Print successful! Check your printer.");
                    tvStatus.setText("Status: ✓ Printed successfully!");
                });

            } catch (Exception e) {
                e.printStackTrace();
                final String errorMsg = e.getMessage();
                runOnUiThread(() -> {
                    showMessage("Print error: " + errorMsg);
                    tvStatus.setText("Status: Error - " + errorMsg);
                });
            } finally {
                // Clean up
                try {
                    if (outputStream != null) outputStream.close();
                    if (socket != null) socket.close();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}