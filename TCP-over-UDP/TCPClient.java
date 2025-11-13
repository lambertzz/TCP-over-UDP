import java.io.*;
import java.net.*;
import java.util.*;

public class TCPClient {

    DatagramSocket socket;
    InetAddress serverIP;

    int serverPort;

    byte[] fileData;

    double cwnd = 1.0;
    int ssthresh = 64;
    int base = 0;
    int nextSeq = 0;

    HashMap<Integer, byte[]> sentPackets = new HashMap<>();

    int dupAckCount = 0;
    int lastAckReceived = -1;

    ArrayList<String> cwndLog = new ArrayList<>();
    ArrayList<String> retransLog = new ArrayList<>();
    long startTime;
    int totalRetrans = 0;

    public TCPClient(String host, int port, String filename) throws Exception {

        socket = new DatagramSocket();
        socket.setSoTimeout(500);
        serverIP = InetAddress.getByName(host);
        serverPort = port;

        FileInputStream fis = new FileInputStream(filename);
        fileData = new byte[fis.available()];
        fis.read(fileData);
        fis.close();

        startTime = System.currentTimeMillis();
    }

    public void sendFile() throws Exception {

        while (base < fileData.length) {

            // send packets
            while (nextSeq < base + (int)(cwnd * 1024) && nextSeq < fileData.length) {
                byte[] packet = makePacket(nextSeq);
                sentPackets.put(nextSeq, packet);
                sendPacket(packet);
                nextSeq += 1024;
            }

            try {

                byte[] ackBuf = new byte[4];
                DatagramPacket ackPkt = new DatagramPacket(ackBuf, 4);
                socket.receive(ackPkt);

                int ack = bytesToInt(ackBuf);
                handleAck(ack);

            } catch (SocketTimeoutException e) {
                
                if (nextSeq >= fileData.length && base + 2048 >= fileData.length) {
                    break;
                }
                handleTimeout();
            }
        }

        saveLogs();
        socket.close();
        System.out.println("Transfer complete");

    }

    void handleAck(int ack) {

        logMetrics();

        if (ack > base) {
            int numAcked = (ack - base) / 1024;
            base = ack;
            dupAckCount = 0;

            // update cwnd
            if (cwnd < ssthresh) {
                cwnd += numAcked;
            } else {

                cwnd += (double)numAcked / cwnd;
            }

            lastAckReceived = ack;

        } else if (ack == lastAckReceived) {
    
            dupAckCount++;

            if (dupAckCount == 3) {
    
                System.out.println("Fast retransmit seq=" + ack);
                ssthresh = Math.max((int)(cwnd / 2), 2);
                cwnd = ssthresh + 3;

                retransmit(ack);
                totalRetrans++;

            } else if (dupAckCount > 3) {
                cwnd += 1;
                }
        }
        }

    void handleTimeout() {
        System.out.println("Timeout seq=" + base);
        ssthresh = Math.max((int)(cwnd / 2), 2);
        cwnd = 1;
        nextSeq = base;
        retransmit(base);
        totalRetrans++;
        logMetrics();
    }

    void retransmit(int seq) {
        try {

            byte[] packet = sentPackets.get(seq);
            if (packet != null) {
                sendPacket(packet);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    byte[] makePacket(int seq) {
        int dataLen = Math.min(1024, fileData.length - seq);
        byte[] packet = new byte[6 + dataLen];

        packet[0] = (byte)(seq >> 24);
        packet[1] = (byte)(seq >> 16);
        packet[2] = (byte)(seq >> 8);
        packet[3] = (byte)seq;

        // calculate checksum
        int sum = 0;
        for (int i = 0; i < dataLen; i++) {
            sum += fileData[seq + i] & 0xFF;
            }
        int checksum = sum % 65535;
        packet[4] = (byte)(checksum >> 8);
        packet[5] = (byte)checksum;

        System.arraycopy(fileData, seq, packet, 6, dataLen);

        return packet;
        }

    void sendPacket(byte[] packet) throws Exception {
        DatagramPacket pkt = new DatagramPacket(packet, packet.length, serverIP, serverPort);
        socket.send(pkt);
    }

    int bytesToInt(byte[] b) {
        return ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) |
               ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
    }

    void logMetrics() {

        long time = System.currentTimeMillis() - startTime;
        cwndLog.add(time + "," + cwnd);
        retransLog.add(time + "," + totalRetrans);
        }

    void saveLogs() throws Exception {
        PrintWriter pw = new PrintWriter("cwnd.csv");
        pw.println("time,cwnd");
        for (String line : cwndLog) pw.println(line);
        pw.close();

        pw = new PrintWriter("retrans.csv");
        pw.println("time,retransmissions");
        for (String line : retransLog) pw.println(line);
        pw.close();

    }

    public static void main(String[] args) throws Exception {

        if (args.length < 3) {
            System.out.println("Usage: java TCPClient <host> <port> <file>");
            return;

        }

        TCPClient client = new TCPClient(args[0], Integer.parseInt(args[1]), args[2]);
        client.sendFile();
    }
    }
