package com.example.dronecontroller;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DroneConnection {
    private static final String ESP32_IP = "192.168.4.1"; // ESP32 AP mode IP
    private static final int CONTROL_PORT = 8080;
    private static final int TELEMETRY_PORT = 8081;

    private DatagramSocket controlSocket;
    private DatagramSocket telemetrySocket;
    private ExecutorService executor;
    private boolean isConnected = false;
    private TelemetryListener telemetryListener;

    public interface TelemetryListener {
        void onTelemetryReceived(float height, float pitch, float roll, float yaw);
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
                // Create control packet
                ByteBuffer buffer = ByteBuffer.allocate(20);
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
                buffer.putInt(0xFF); // Command identifier for height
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
            while (isConnected) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    telemetrySocket.receive(packet);

                    ByteBuffer data = ByteBuffer.wrap(packet.getData());
                    float height = data.getFloat();
                    float pitch = data.getFloat();
                    float roll = data.getFloat();
                    float yaw = data.getFloat();

                    if (telemetryListener != null) {
                        telemetryListener.onTelemetryReceived(height, pitch, roll, yaw);
                    }
                } catch (Exception e) {
                    if (isConnected && telemetryListener != null) {
                        telemetryListener.onConnectionLost();
                    }
                }
            }
        });
    }

    public void setTelemetryListener(TelemetryListener listener) {
        this.telemetryListener = listener;
    }
}