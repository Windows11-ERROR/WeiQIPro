package cn.gcte.weiqibox.weiqi.ui;


import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

public class DeadStoneDialogController {


    @FXML
    private Button cancelButton;

    @FXML
    private Button confirmButton;

    @FXML
    private Pane dialogBoardPane;

    @FXML
    private Label dialogTitleLabel;

    @FXML
    private Label playerLabel;

    @FXML
    private Button skipButton;

    @FXML
    void handleCancel(ActionEvent event) {
        Stage stage = (Stage) ((Button) event.getSource()).getScene().getWindow();
        stage.close();
    }

    @FXML
    void handleConfirm(ActionEvent event) {

    }

    @FXML
    void handleSkip(ActionEvent event) {

    }

    @FXML
    void initialize() {
        assert cancelButton != null : "fx:id=\"cancelButton\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";
        assert confirmButton != null : "fx:id=\"confirmButton\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";
        assert dialogBoardPane != null : "fx:id=\"dialogBoardPane\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";
        assert dialogTitleLabel != null : "fx:id=\"dialogTitleLabel\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";
        assert playerLabel != null : "fx:id=\"playerLabel\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";
        assert skipButton != null : "fx:id=\"skipButton\" was not injected: check your FXML file 'DeadStoneDialog.fxml'.";

    }

}
