package cn.gcte.weiqibox.weiqi.ui;

import java.io.IOException;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

public class StartScreenController {



    public StartScreenController() {
    }

    @FXML
    void startNewGame(ActionEvent event) throws IOException {
        Stage stage = (Stage) ((Button) event.getSource()).getScene().getWindow();

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/GameScreen.fxml")
        );
        Parent root = loader.load();

        // 3. 创建新的 Scene 并设置到 Stage
        Scene scene = new Scene(root, 1400, 900);

        stage.setScene(scene);
        stage.setTitle("围棋对战");
        stage.show();
    }

    @FXML
    void initialize() {

    }

}
