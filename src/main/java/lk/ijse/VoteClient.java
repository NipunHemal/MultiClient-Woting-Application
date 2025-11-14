package lk.ijse;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class VoteClient extends Application {
    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) throws Exception {

        FXMLLoader fxmlLoader = new FXMLLoader(getClass().getResource("/VoteClient.fxml"));
        Scene scene = new Scene(fxmlLoader.load());
        stage.setScene(scene);

        VoteClientController controller = fxmlLoader.getController();

        // Ensure the network connection is closed when the window is closed
        stage.setOnCloseRequest(event -> {
            System.out.println("Shutting down client...");
            controller.shutdown();
            Platform.exit();
        });

        stage.setTitle("Client");
        stage.show();
    }
}
