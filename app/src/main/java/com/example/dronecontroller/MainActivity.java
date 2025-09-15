package com.example.dronecontroller;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends AppCompatActivity {

    private JoystickView leftJoystick;
    private JoystickView rightJoystick;
    private Button stopButton;
    private Button armButton;
    private Button setHeightButton;
    private EditText heightInput;
    private TextView heightDisplay;
    private TextView pitchDisplay;
    private TextView rollDisplay;
    private TextView yawDisplay;
    private TextView connectionStatus; // Add this

    private DroneConnection droneConnection; // Add this

    private boolean isArmed = false;
    private float throttle = 0;
    private float yaw = 0;
    private float pitch = 0;
    private float roll = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeViews();
        setupListeners();
        setupDroneConnection(); // Add this method call
    }

    private void initializeViews() {
        leftJoystick = findViewById(R.id.leftJoystick);
        rightJoystick = findViewById(R.id.rightJoystick);
        stopButton = findViewById(R.id.stopButton);
        armButton = findViewById(R.id.armButton);
        setHeightButton = findViewById(R.id.setHeightButton);
        heightInput = findViewById(R.id.heightInput);
        heightDisplay = findViewById(R.id.heightDisplay);
        pitchDisplay = findViewById(R.id.pitchDisplay);
        rollDisplay = findViewById(R.id.rollDisplay);
        yawDisplay = findViewById(R.id.yawDisplay);
        connectionStatus = findViewById(R.id.connectionStatus); // Add this
    }

    private void setupListeners() {
        // Left joystick controls throttle (Y) and yaw (X)
        leftJoystick.setOnJoystickMoveListener((percentX, percentY) -> {
            throttle = (percentY + 1) / 2; // Convert -1 to 1 range to 0 to 1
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
            public void onTelemetryReceived(float height, float pitch, float roll, float yaw) {
                runOnUiThread(() -> {
                    heightDisplay.setText(String.format("Height: %.0f cm", height));
                    pitchDisplay.setText(String.format("Pitch: %.1f°", pitch));
                    rollDisplay.setText(String.format("Roll: %.1f°", roll));
                    yawDisplay.setText(String.format("Yaw: %.1f°", yaw));

                    // Update connection status to connected
                    connectionStatus.setText("Status: Connected");
                    connectionStatus.setTextColor(getColor(android.R.color.holo_green_dark));
                });
            }

            @Override
            public void onConnectionLost() {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Connection Lost!", Toast.LENGTH_SHORT).show();
                    emergencyStop();

                    // Update connection status
                    connectionStatus.setText("Status: Disconnected");
                    connectionStatus.setTextColor(getColor(android.R.color.holo_red_dark));
                });
            }
        });

        // Connect when activity starts
        droneConnection.connect();

        // Initially show as connecting
        connectionStatus.setText("Status: Connecting...");
        connectionStatus.setTextColor(getColor(android.R.color.holo_orange_dark));
    }

    private void emergencyStop() {
        isArmed = false;
        throttle = 0;
        yaw = 0;
        pitch = 0;
        roll = 0;
        armButton.setText("ARM");
        armButton.setBackgroundColor(getColor(android.R.color.holo_green_dark));

        droneConnection.sendEmergencyStop();
        Toast.makeText(this, "EMERGENCY STOP!", Toast.LENGTH_SHORT).show();
    }

    private void toggleArm() {
        isArmed = !isArmed;
        if (isArmed) {
            armButton.setText("DISARM");
            armButton.setBackgroundColor(getColor(android.R.color.holo_orange_dark));
            Toast.makeText(this, "Drone Armed - Be Careful!", Toast.LENGTH_SHORT).show();
        } else {
            armButton.setText("ARM");
            armButton.setBackgroundColor(getColor(android.R.color.holo_green_dark));
            Toast.makeText(this, "Drone Disarmed", Toast.LENGTH_SHORT).show();
        }
        sendControlCommand(); // Send current state to drone
    }

    private void setTargetHeight() {
        String heightStr = heightInput.getText().toString();
        if (!heightStr.isEmpty()) {
            int targetHeight = Integer.parseInt(heightStr);
            droneConnection.sendTargetHeight(targetHeight);
            Toast.makeText(this, "Target height set: " + targetHeight + " cm", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendControlCommand() {
        if (droneConnection != null) {
            droneConnection.sendControlCommand(throttle, yaw, pitch, roll, isArmed);
        }
    }

    private void updateTelemetryDisplay() {
        // This method is now handled by the telemetry listener
        // Keeping it here for any local display updates if needed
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