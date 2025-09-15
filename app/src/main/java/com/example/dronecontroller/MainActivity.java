package com.example.dronecontroller;

import androidx.appcompat.app.AppCompatActivity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private JoystickView leftJoystick;
    private JoystickView rightJoystick;
    private Button stopButton;
    private Button armButton;
    private Button setHeightButton;
    private EditText heightInput;
    private TextView heightDisplay;
    private TextView gyroHeightDisplay;
    private TextView pitchDisplay;
    private TextView rollDisplay;
    private TextView yawDisplay;
    private TextView connectionStatus;
    private TextView batteryDisplay;
    private TextView armedStatus;

    private DroneConnection droneConnection;
    private Handler uiHandler;

    private boolean isArmed = false;
    private float throttle = 0;
    private float yaw = 0;
    private float pitch = 0;
    private float roll = 0;

    // Smoothing for display
    private float displayPitch = 0;
    private float displayRoll = 0;
    private float displayYaw = 0;
    private float displayHeight = 0;
    private static final float DISPLAY_SMOOTHING = 0.8f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        uiHandler = new Handler(Looper.getMainLooper());

        initializeViews();
        setupListeners();
        setupDroneConnection();
    }

    private void initializeViews() {
        leftJoystick = findViewById(R.id.leftJoystick);
        rightJoystick = findViewById(R.id.rightJoystick);
        stopButton = findViewById(R.id.stopButton);
        armButton = findViewById(R.id.armButton);
        setHeightButton = findViewById(R.id.setHeightButton);
        heightInput = findViewById(R.id.heightInput);
        heightDisplay = findViewById(R.id.heightDisplay);
        gyroHeightDisplay = findViewById(R.id.gyroHeightDisplay);
        pitchDisplay = findViewById(R.id.pitchDisplay);
        rollDisplay = findViewById(R.id.rollDisplay);
        yawDisplay = findViewById(R.id.yawDisplay);
        connectionStatus = findViewById(R.id.connectionStatus);
        batteryDisplay = findViewById(R.id.batteryDisplay);
        armedStatus = findViewById(R.id.armedStatus);
    }

    private void setupListeners() {
        // Left joystick controls throttle (Y) and yaw (X)
        leftJoystick.setOnJoystickMoveListener((percentX, percentY) -> {
            throttle = (percentY + 1) / 2;
            yaw = percentX;
            sendControlCommand();
        });

        // Right joystick controls pitch (Y) and roll (X)
        rightJoystick.setOnJoystickMoveListener((percentX, percentY) -> {
            roll = percentX;
            pitch = percentY;
            sendControlCommand();
        });

        stopButton.setOnClickListener(v -> emergencyStop());
        armButton.setOnClickListener(v -> toggleArm());
        setHeightButton.setOnClickListener(v -> setTargetHeight());
    }

    private void setupDroneConnection() {
        droneConnection = new DroneConnection();
        droneConnection.setTelemetryListener(new DroneConnection.TelemetryListener() {
            @Override
            public void onTelemetryReceived(DroneConnection.TelemetryData data) {
                uiHandler.post(() -> updateTelemetryDisplay(data));
            }

            @Override
            public void onConnectionLost() {
                uiHandler.post(() -> {
                    Toast.makeText(MainActivity.this, "Connection Lost!", Toast.LENGTH_SHORT).show();
                    emergencyStop();

                    connectionStatus.setText("Status: Disconnected");
                    connectionStatus.setTextColor(Color.RED);
                });
            }
        });

        droneConnection.connect();

        connectionStatus.setText("Status: Connecting...");
        connectionStatus.setTextColor(Color.YELLOW);
    }

    private void updateTelemetryDisplay(DroneConnection.TelemetryData data) {
        // Update connection status
        connectionStatus.setText("Status: Connected");
        connectionStatus.setTextColor(Color.GREEN);

        // Smooth the display values
        displayHeight = DISPLAY_SMOOTHING * displayHeight + (1 - DISPLAY_SMOOTHING) * data.height;
        displayPitch = DISPLAY_SMOOTHING * displayPitch + (1 - DISPLAY_SMOOTHING) * data.pitch;
        displayRoll = DISPLAY_SMOOTHING * displayRoll + (1 - DISPLAY_SMOOTHING) * data.roll;
        displayYaw = DISPLAY_SMOOTHING * displayYaw + (1 - DISPLAY_SMOOTHING) * data.yaw;

        // Update altitude displays
        heightDisplay.setText(String.format(Locale.US, "%.1f m", displayHeight / 100.0f));
        gyroHeightDisplay.setText(String.format(Locale.US, "Gyro: %.1f m", data.gyroHeight / 100.0f));

        // Update orientation displays with fixed decimal places
        pitchDisplay.setText(String.format(Locale.US, "P: %+.1f°", displayPitch));
        rollDisplay.setText(String.format(Locale.US, "R: %+.1f°", displayRoll));
        yawDisplay.setText(String.format(Locale.US, "Y: %+.1f°", displayYaw));

        // Update battery display with color coding
        batteryDisplay.setText(String.format(Locale.US, "Battery: %.2fV (%.0f%%)",
                data.batteryVoltage, data.getBatteryPercentage()));

        if (data.batteryVoltage < 10.8f) {
            batteryDisplay.setTextColor(Color.RED);
        } else if (data.batteryVoltage < 11.1f) {
            batteryDisplay.setTextColor(Color.YELLOW);
        } else {
            batteryDisplay.setTextColor(Color.GREEN);
        }

        // Update armed status
        if (data.armed) {
            armedStatus.setText("ARMED");
            armedStatus.setTextColor(Color.parseColor("#FF6600"));
            if (!isArmed) {
                isArmed = true;
                armButton.setText("DISARM");
                armButton.setBackgroundColor(Color.parseColor("#FF6600"));
            }
        } else {
            armedStatus.setText("DISARMED");
            armedStatus.setTextColor(Color.GRAY);
            if (isArmed) {
                isArmed = false;
                armButton.setText("ARM");
                armButton.setBackgroundColor(Color.parseColor("#4CAF50"));
            }
        }
    }

    private void emergencyStop() {
        isArmed = false;
        throttle = 0;
        yaw = 0;
        pitch = 0;
        roll = 0;
        armButton.setText("ARM");
        armButton.setBackgroundColor(Color.parseColor("#4CAF50"));

        droneConnection.sendEmergencyStop();
        Toast.makeText(this, "EMERGENCY STOP!", Toast.LENGTH_SHORT).show();

        // Visual feedback
        stopButton.setBackgroundColor(Color.parseColor("#AA0000"));
        uiHandler.postDelayed(() -> stopButton.setBackgroundColor(Color.RED), 200);
    }

    private void toggleArm() {
        if (!isArmed && throttle > 0.1) {
            Toast.makeText(this, "Throttle must be at minimum to arm!", Toast.LENGTH_SHORT).show();
            return;
        }

        isArmed = !isArmed;
        if (isArmed) {
            armButton.setText("DISARM");
            armButton.setBackgroundColor(Color.parseColor("#FF6600"));
            Toast.makeText(this, "Drone Armed - Be Careful!", Toast.LENGTH_SHORT).show();
        } else {
            armButton.setText("ARM");
            armButton.setBackgroundColor(Color.parseColor("#4CAF50"));
            Toast.makeText(this, "Drone Disarmed", Toast.LENGTH_SHORT).show();
        }
        sendControlCommand();
    }

    private void setTargetHeight() {
        String heightStr = heightInput.getText().toString();
        if (!heightStr.isEmpty()) {
            try {
                int targetHeight = Integer.parseInt(heightStr);
                if (targetHeight < 0 || targetHeight > 300) {
                    Toast.makeText(this, "Height must be between 0-300 cm", Toast.LENGTH_SHORT).show();
                    return;
                }
                droneConnection.sendTargetHeight(targetHeight);
                Toast.makeText(this, "Target height set: " + targetHeight + " cm", Toast.LENGTH_SHORT).show();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Invalid height value", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void sendControlCommand() {
        if (droneConnection != null) {
            droneConnection.sendControlCommand(throttle, yaw, pitch, roll, isArmed);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Safety: disarm when app goes to background
        if (isArmed) {
            emergencyStop();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        emergencyStop();
        if (droneConnection != null) {
            droneConnection.disconnect();
        }
    }
}