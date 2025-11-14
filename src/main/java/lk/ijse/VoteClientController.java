package lk.ijse;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Map;

public class VoteClientController {

    // --- FXML Injected Fields ---
    @FXML private TextField usernameField;
    @FXML private Button connectButton;
    @FXML private ToggleGroup votingGroup;
    @FXML private Button submitButton;
    @FXML private PieChart resultsChart;
    @FXML private Label statusLabel;

    // --- Networking Fields ---
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private static final String SERVER_ADDRESS = "localhost";
    private static final int SERVER_PORT = 5000;

    private Task<Void> listenerTask; // Background task for listening to server

    // Data for the PieChart
    private ObservableList<PieChart.Data> pieChartData =
            FXCollections.observableArrayList(
                    new PieChart.Data("Option A", 0),
                    new PieChart.Data("Option B", 0),
                    new PieChart.Data("Option C", 0)
            );

    @FXML
    private void initialize() {
        // Set the pie chart to use our observable data list
        resultsChart.setData(pieChartData);
        resultsChart.setTitle("Live Voting Results");
        resultsChart.setLegendVisible(true);
    }

    @FXML
    protected void handleConnect() {
        String username = usernameField.getText().trim();
        if (username.isEmpty()) {
            statusLabel.setText("Status: Please enter a username.");
            return;
        }

        try {
            // 1. Connect to the server
            socket = new Socket(SERVER_ADDRESS, SERVER_PORT);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            // 2. Send the username
            out.writeObject(username);
            out.flush();

            // 3. Start the background listener task
            startServerListener();

            // 4. Update UI
            connectButton.setDisable(true);
            usernameField.setDisable(true);
            submitButton.setDisable(false); // Enable voting
            statusLabel.setText("Status: Connected as " + username);

        } catch (IOException e) {
            statusLabel.setText("Status: Connection failed. Is server running?");
            System.err.println("Connection error: " + e.getMessage());
        }
    }

    @FXML
    protected void handleSubmitVote() {
        RadioButton selected = (RadioButton) votingGroup.getSelectedToggle();
        if (selected == null) {
            statusLabel.setText("Status: Please select an option.");
            return;
        }

        String vote = selected.getUserData().toString(); // "A", "B", or "C"

        try {
            // Send the vote to the server
            out.writeObject(vote);
            out.flush();

            // Disable button after voting (as per requirement)
            submitButton.setDisable(true);
            statusLabel.setText("Status: Vote cast for " + selected.getText() + ". Waiting for results...");

        } catch (IOException e) {
            statusLabel.setText("Status: Error sending vote. " + e.getMessage());
        }
    }

    /**
     * Creates and starts a background Task to listen for updates from the server.
     */
    private void startServerListener() {
        listenerTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try {
                    // This loop runs forever on the background thread
                    while (!isCancelled()) {
                        // 1. Read the new vote map from the server (blocks here)
                        Map<String, Integer> newVoteCounts = (Map<String, Integer>) in.readObject();

                        // 2. Send the update to the JavaFX Application Thread
                        Platform.runLater(() -> {
                            updateChart(newVoteCounts);
                            statusLabel.setText("Status: Results updated!");
                        });
                    }
                } catch (Exception e) {
                    if (!isCancelled()) {
                        // Handle unexpected disconnection
                        Platform.runLater(() -> statusLabel.setText("Status: Connection lost. " + e.getMessage()));
                    }
                }
                return null;
            }
        };

        // Start the background thread
        Thread thread = new Thread(listenerTask);
        thread.setDaemon(true); // Ensures thread exits when app closes
        thread.start();
    }

    /**
     * Safely updates the PieChart with new vote counts.
     * This method is called by the listener task via Platform.runLater(),
     * so it is guaranteed to run on the JavaFX Application Thread.
     */
    private void updateChart(Map<String, Integer> voteCounts) {
        // We update the *values* of the existing PieChart.Data objects
        // The PieChart will automatically observe and animate the change
        for (PieChart.Data slice : pieChartData) {
            String optionName = slice.getName(); // "Option A", "Option B", etc.

            if (optionName.equals("Option A")) {
                slice.setPieValue(voteCounts.getOrDefault("A", 0));
            } else if (optionName.equals("Option B")) {
                slice.setPieValue(voteCounts.getOrDefault("B", 0));
            } else if (optionName.equals("Option C")) {
                slice.setPieValue(voteCounts.getOrDefault("C", 0));
            }
        }
    }

    /**
     * Called by the main application when the window is closed.
     * Cleans up network resources.
     */
    public void shutdown() {
        if (listenerTask != null) {
            listenerTask.cancel(true);
        }
        try {
            if (out != null) out.close();
            if (in != null) in.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}