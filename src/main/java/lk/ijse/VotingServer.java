package lk.ijse;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class VotingServer {

    private static final int PORT = 5000;

    private Map<String, Integer> voteCounts = new ConcurrentHashMap<>();

    private List<ClientHandler> clients = new CopyOnWriteArrayList<>();

    public VotingServer() {
        // Initialize vote counts
        voteCounts.put("A", 0);
        voteCounts.put("B", 0);
        voteCounts.put("C", 0);
    }

    public void startServer() {
        System.out.println("Voting Server started on port " + PORT + "...");
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            while (true) {
                // Wait for a new client connection
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket.getInetAddress());

                // Create a new thread for each client
                ClientHandler clientHandler = new ClientHandler(clientSocket, this);
                clients.add(clientHandler);
                clientHandler.start();
            }

        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }

    public synchronized void recordVote(String option) {
        voteCounts.merge(option, 1, Integer::sum);
        System.out.println("Vote received for: " + option + ". Current counts: " + voteCounts);
        broadcastResults();
    }

    // Send the latest vote counts to every connected client
    public void broadcastResults() {
        System.out.println("Broadcasting results to " + clients.size() + " clients...");
        for (ClientHandler client : clients) {
            client.sendUpdate(voteCounts);
        }
    }

    // Called by ClientHandler when a client disconnects
    public void removeClient(ClientHandler clientHandler) {
        clients.remove(clientHandler);
        System.out.println("Client disconnected. " + clients.size() + " clients remaining.");
    }

    // Getter for new clients to get the current state
    public Map<String, Integer> getVoteCounts() {
        return voteCounts;
    }

    public static void main(String[] args) {
        VotingServer server = new VotingServer();
        server.startServer();
    }
}

class ClientHandler extends Thread {

    private Socket socket;
    private VotingServer server;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private boolean hasVoted = false;
    private String username;

    public ClientHandler(Socket socket, VotingServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            this.username = (String) in.readObject();
            System.out.println(username + " has joined.");

            sendUpdate(server.getVoteCounts());

            while (true) {
                String vote = (String) in.readObject();

                if (!hasVoted) {
                    hasVoted = true;
                    server.recordVote(vote);
                } else {
                    System.out.println(username + " tried to vote again.");
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Error handling client " + username + ": " + e.getMessage());
        }

//        finally {
//            server.removeClient(this);
//            try {
//                if (out != null) out.close();
//                if (in != null) in.close();
//                if (socket != null) socket.close();
//            } catch (IOException e) {
//                e.printStackTrace();
//            }
//        }
    }

    public void sendUpdate(Map<String, Integer> voteCounts) {
        try {
            synchronized (out) {
                out.writeObject(voteCounts);
                out.reset(); // Clear cache to ensure fresh object is sent
            }
        } catch (IOException e) {
            System.err.println("Failed to send update to " + username + ": " + e.getMessage());
        }
    }
}