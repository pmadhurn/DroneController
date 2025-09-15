package com.example.dronecontroller;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DroneConnection {
    private static final String ESP32_IP = "192.168.4.1";
    private static final int CONTROL_PORT = 8080;
    private static final int TELEMETRY_PORT = 8081;

    private DatagramSocket controlSocket;
    private DatagramSocket telemetrySocket;
    private ExecutorService executor;
    private boolean isConnected = false;
    private boolean connectionLostReported = false; // Add this flag
    private TelemetryListener telemetryListener;

    // Telemetry data structure
    public static class TelemetryData {
        public float height;
        public float pitch;
        public float roll;
        public float yaw;
        public float batteryVoltage;
        public float gyroHeight;
        public boolean armed;

        // Calculate battery percentage for 3S LiPo
        public float getBatteryPercentage() {
            // 3S battery: 12.6V (full) to 10.5V (empty)
            if (batteryVoltage >= 12.6f) return 100f;
            if (batteryVoltage <= 10.5f) return 0f;
            return ((batteryVoltage - 10.5f) / (12.6f - 10.5f)) * 100f;
        }

        public String getBatteryStatus() {
            if (batteryVoltage < 10.8f) return "CRITICAL";
            if (batteryVoltage < 11.1f) return "LOW";
            return "GOOD";
        }
    }

    public interface TelemetryListener {
        void onTelemetryReceived(TelemetryData data);
        void onConnectionLost();
    }

    public DroneConnection() {
        executor = Executors.newFixedThreadPool(2);
    }

    public void connect() {
        try {
            controlSocket = new DatagramSocket();
            telemetrySocket = new DatagramSocket(TELEMETRY_PORT);
            isConnected = true;
            connectionLostReported = false; // Reset flag on connect
            startTelemetryReceiver();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void disconnect() {
        isConnected = false;
        if (controlSocket != null) {
            controlSocket.close();
        }
        if (telemetrySocket != null) {
            telemetrySocket.close();
        }
        executor.shutdown();
    }

    public void sendControlCommand(float throttle, float yaw, float pitch, float roll, boolean armed) {
        if (!isConnected) return;

        executor.execute(() -> {
            try {
                ByteBuffer buffer = ByteBuffer.allocate(20);
                buffer.order(ByteOrder.LITTLE_ENDIAN);
                buffer.putFloat(throttle);
                buffer.putFloat(yaw);
                buffer.putFloat(pitch);
                buffer.putFloat(roll);
                buffer.putInt(armed ? 1 : 0);

                byte[] data = buffer.array();
                InetAddress address = InetAddress.getByName(ESP32_IP);
                DatagramPacket packet = new DatagramPacket(data, data.length, address, CONTROL_PORT);
                controlSocket.send(packet);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    public void sendEmergencyStop() {
        sendControlCommand(0, 0, 0, 0, false);
    }

    public void sendTargetHeight(int heightCm) {
        if (!isConnected) return;

        executor.execute(() -> {
            try {
                ByteBuffer buffer = ByteBuffer.allocate(8);
                buffer.order(ByteOrder.LITTLE_ENDIAN);
                buffer.putInt(0xFF);
                buffer.putInt(heightCm);

                byte[] data = buffer.array();
                InetAddress address = InetAddress.getByName(ESP32_IP);
                DatagramPacket packet = new DatagramPacket(data, data.length, address, CONTROL_PORT);
                controlSocket.send(packet);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void startTelemetryReceiver() {
        executor.execute(() -> {
            byte[] buffer = new byte[1024];
            long lastReceiveTime = System.currentTimeMillis();

            while (isConnected) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    telemetrySocket.setSoTimeout(100); // 100ms timeout

                    try {
                        telemetrySocket.receive(packet);
                        lastReceiveTime = System.currentTimeMillis();
                        connectionLostReported = false; // Reset flag on successful receive

                        if (packet.getLength() >= 28) { // Extended telemetry packet size
                            ByteBuffer data = ByteBuffer.wrap(packet.getData());
                            data.order(ByteOrder.LITTLE_ENDIAN);

                            TelemetryData telemetry = new TelemetryData();
                            telemetry.height = data.getFloat();
                            telemetry.pitch = data.getFloat();
                            telemetry.roll = data.getFloat();
                            telemetry.yaw = data.getFloat();
                            telemetry.batteryVoltage = data.getFloat();
                            telemetry.gyroHeight = data.getFloat();
                            telemetry.armed = data.get() != 0;

                            if (telemetryListener != null) {
                                telemetryListener.onTelemetryReceived(telemetry);
                            }
                        }
                    } catch (Exception e) {
                        // Check for connection timeout
                        if (System.currentTimeMillis() - lastReceiveTime > 2000) {
                            if (isConnected && telemetryListener != null && !connectionLostReported) {
                                connectionLostReported = true; // Set flag to prevent repeated calls
                                telemetryListener.onConnectionLost();
                            }
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }

    public void setTelemetryListener(TelemetryListener listener) {
        this.telemetryListener = listener;
    }

    // Add method to reset connection state (useful for reconnection attempts)
    public void resetConnectionState() {
        connectionLostReported = false;
    }
}