import java.io.*;
import java.net.*;
import java.util.*;

public class TCPServer {


    DatagramSocket socket;
    double lossRate;
    Random rand = new Random();

    HashMap<Integer, byte[]> receivedData = new HashMap<>();
    int nextExpected = 0;

    ArrayList<AckInfo> pendingAcks = new ArrayList<>();

    long lastAckTime = 0;
    long lastPacketTime = 0;

    class AckInfo {

        int ackNum;
        InetAddress addr;
        int port;

        AckInfo(int ackNum, InetAddress addr, int port) {
            this.ackNum = ackNum;
            this.addr = addr;
            this.port = port;
        }
        }

    public TCPServer(int port, double lossRate) throws Exception {
        socket = new DatagramSocket(port);
        socket.setSoTimeout(50); // short timeout
        this.lossRate = lossRate;
        lastAckTime = System.currentTimeMillis();

        lastPacketTime = System.currentTimeMillis();

        System.out.println("Server started on port " + port);
        System.out.println("Loss rate: " + (lossRate * 100) + "%");
    }

    public void start() throws Exception {
        FileOutputStream fos = new FileOutputStream("received.txt");

        while (true) {

            try {
                byte[] buf = new byte[1030];

                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                socket.receive(pkt);

                // simulate packet loss
                if (rand.nextDouble() < lossRate) {
                    System.out.println("Packet dropped");
                    continue;
                }

                byte[] data = pkt.getData();
                int len = pkt.getLength();

                int seq = bytesToInt(data);

                int receivedChecksum = ((data[4] & 0xFF) << 8) | (data[5] & 0xFF);

                int dataLen = len - 6;
                byte[] payload = new byte[dataLen];

                System.arraycopy(data, 6, payload, 0, dataLen);

                // validate checksum
                int sum = 0;
                for (int i = 0; i < dataLen; i++) {
                    sum += payload[i] & 0xFF;
                }
                int calcChecksum = sum % 65535;

                if (calcChecksum != receivedChecksum) {
                    System.out.println("Checksum error seq=" + seq);
                    continue;
                }

                receivedData.put(seq, payload);

                lastPacketTime = System.currentTimeMillis();

                while (receivedData.containsKey(nextExpected)) {
                    byte[] chunk = receivedData.get(nextExpected);
                    fos.write(chunk);
                    receivedData.remove(nextExpected);
                    nextExpected += 1024;
                }

                pendingAcks.add(new AckInfo(nextExpected, pkt.getAddress(), pkt.getPort()));

            } catch (SocketTimeoutException e) {
                // timeout
                }

            // send acks
            long now = System.currentTimeMillis();

            if (now - lastAckTime >= 100 && pendingAcks.size() > 0) {
                for (AckInfo ack : pendingAcks) {
                    sendAck(ack.ackNum, ack.addr, ack.port);
                }

                pendingAcks.clear();
                lastAckTime = now;
            }


            long now2 = System.currentTimeMillis();
            if (nextExpected > 0 && now2 - lastPacketTime > 5000) {
                System.out.println("Transfer complete!");
                fos.close();
                break;
            }
        }

        socket.close();
     }

    void sendAck(int ackNum, InetAddress addr, int port) throws Exception {
        byte[] ackData = new byte[4];

        ackData[0] = (byte)(ackNum >> 24);
        ackData[1] = (byte)(ackNum >> 16);
        ackData[2] = (byte)(ackNum >> 8);
        ackData[3] = (byte)ackNum;

        DatagramPacket ackPkt = new DatagramPacket(ackData, 4, addr, port);
        socket.send(ackPkt);
        System.out.println("ACK " + ackNum);
        }

    int bytesToInt(byte[] b) {
        return ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) |
               ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
    }

    public static void main(String[] args) throws Exception {

        if (args.length < 2) {
            System.out.println("Usage: java TCPServer <port> <loss_rate>");
            System.out.println("Example: java TCPServer 9000 0.1");
            return;
        }

        int port = Integer.parseInt(args[0]);
        double loss = Double.parseDouble(args[1]);

        TCPServer server = new TCPServer(port, loss);
        server.start();
    }
    }
