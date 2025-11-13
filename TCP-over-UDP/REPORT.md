Congestion Control Implementation

I implemented the congestion control mechanisms in my TCPClient.java file. For slow start, I began with a congestion window of 1.0 (as a double to handle fractional values) and increased it by the number of acknowledged packets when below the ssthresh of 64. This provided the exponential growth characteristic of slow start.

For congestion avoidance, once cwnd exceeded ssthresh, I increased it more gradually using cwnd += (double)numAcked / cwnd, which gives the linear growth of about one packet per RTT. The double data type was necessary to handle the fractional increments properly.

I implemented fast retransmit by tracking duplicate ACKs in the dupAckCount variable. When three duplicates were detected, I immediately retransmitted the missing packet, set ssthresh to half the current cwnd, and set cwnd to ssthresh + 3 as specified in the fast recovery mechanism.

Timeout and Retransmission Handling

I handled timeouts by setting the socket timeout to 500ms in the client constructor. When a SocketTimeoutException occurred, I treated it as packet loss and implemented the full recovery: setting ssthresh to max(cwnd/2, 2), resetting cwnd to 1, and retransmitting from the base sequence number. I maintained a sentPackets HashMap that stored all transmitted packets, allowing efficient retransmission when needed.

For retransmissions, I used both the timeout mechanism and fast retransmit. Each retransmission was logged and counted in the totalRetrans variable for graphing purposes.

Graph Insights and Observations

Based on my graph data, with 1% packet loss, the congestion window shows rapid growth reaching up to 100 packets within 2 seconds, demonstrating effective slow start and congestion avoidance with minimal interruptions. The retransmissions are infrequent, with only a few packets needing retransmission.

At 10% packet loss, the cwnd graph shows more volatility, growing to around 50 packets but with visible drops indicating timeout events. The transfer takes longer (up to 17.5 seconds) and the sawtooth pattern is clearly visible. Retransmissions occur more consistently throughout the transfer.

With 50% packet loss, the performance severely degrades. The cwnd struggles to grow significantly, frequently resetting to 1, and the transfer takes up to 40 seconds. The retransmission graph shows a steep, nearly linear increase as many packets require multiple transmission attempts.

Challenges and Lessons Learned

The main challenge I faced was properly tracking duplicate ACKs and distinguishing them from new ACKs. I solved this by maintaining lastAckReceived and resetting dupAckCount when new data was acknowledged.

Another challenge was simulating the 100ms RTT on the server side. I implemented this in TCPServer.java by queuing ACKs in the pendingAcks list and sending them in batches every 100ms, rather than acknowledging packets immediately.

Handling the cumulative ACK semantics required careful management of the nextExpected variable and storing out-of-order packets in the receivedData HashMap until they could be written in sequence.

This implementation gave me practical understanding of how TCP's congestion control mechanisms interact and why they're designed as they are. The dramatic performance difference between low and high loss scenarios clearly shows why modern networks strive to maintain low packet loss rates for efficient data transfer.