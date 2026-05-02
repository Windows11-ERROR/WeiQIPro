package cn.gcte.weiqibox.weiqi.ui;

import java.io.IOException;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

import cn.gcte.weiqibox.weiqi.struct.Position;
import cn.gcte.weiqibox.weiqi.utils.GoGameLogic;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.input.MouseButton;
import javafx.scene.media.AudioClip;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public class GameScreenController {

    private static final int BOARD_SIZE = 19;
    private final int[][] board = new int[BOARD_SIZE][BOARD_SIZE];

    @FXML
    private Label currentPlayerLabel;
    @FXML
    private Button deadStoneButton;
    @FXML
    private Label statusLabel;
    @FXML
    private Canvas boardCanvas;
    @FXML
    private ImageView boardImageView;
    @FXML
    private Label blackCapturesLabel;
    @FXML
    private Label whiteCapturesLabel;
    private int currentPlayer = 1;
    private GraphicsContext gc;
    private double imageSize;
    private double padding;
    private double cellSize;

    //游戏状态
    private Position koPoint = null;
    private int blackCaptures = 0;
    private int whiteCaptures = 0;
    private int consecutivePasses = 0;
    private boolean gameEnded = false;
    private Set<Position> deadStones = new HashSet<>();
    private boolean scoringMode = false;
    private GoGameLogic.TerritoryResult territoryResult = null;
    private Position hoverPosition = null;

    //按钮

    @FXML
    void handleBackToMenu(ActionEvent event) throws IOException {
        Stage stage = (Stage) ((Button) event.getSource()).getScene().getWindow();
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/StartScreen.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1400, 900);
        stage.setScene(scene);
        stage.setTitle("围棋对战");
        stage.show();
    }


    @FXML
    void handleDeadStones(ActionEvent event) {
        if (gameEnded) return;
        showManualScoreInput();
    }


    @FXML
    void handlePass(ActionEvent event) {
        if (gameEnded) return;

        consecutivePasses++;
        String passer = (currentPlayer == 1) ? "黑方" : "白方";

        if (consecutivePasses >= 2) {
            // 双方连续停手 → 对局结束，手动输入分数
            showManualScoreInput();
            return;
        }

        currentPlayer = (currentPlayer == 1) ? 2 : 1;
        currentPlayerLabel.setText(currentPlayer == 1 ? "黑方" : "白方");
        statusLabel.setText(passer + "停一手，" + (currentPlayer == 1 ? "黑方" : "白方") + "落子");
    }


    @FXML
    void handleRestart(ActionEvent event) {
        for (int y = 0; y < BOARD_SIZE; y++) {
            for (int x = 0; x < BOARD_SIZE; x++) {
                board[y][x] = 0;
            }
        }
        currentPlayer = 1;
        koPoint = null;
        blackCaptures = 0;
        whiteCaptures = 0;
        consecutivePasses = 0;
        gameEnded = false;
        deadStones.clear();
        scoringMode = false;
        territoryResult = null;
        currentPlayerLabel.setText("黑方");
        statusLabel.setText("游戏进行中");
        updateLabels();
        redraw();
    }


    @FXML
    void handleBoardMouseMove(MouseEvent event) {
        if (gameEnded) {
            if (hoverPosition != null) {
                hoverPosition = null;
                redraw();
            }
            return;
        }

        Position pos = toPosition(event.getX(), event.getY());

        // 检查距离是否在交叉点附近
        double exactX = padding + pos.x() * cellSize;
        double exactY = padding + pos.y() * cellSize;
        double distance = Math.hypot(event.getX() - exactX, event.getY() - exactY);

        if (distance > cellSize * 0.45) {
            if (hoverPosition != null) {
                hoverPosition = null;
                redraw();
            }
            return;
        }

        if (board[pos.y()][pos.x()] != 0) {
            if (hoverPosition != null) {
                hoverPosition = null;
                redraw();
            }
            return;
        }

        if (!pos.equals(hoverPosition)) {
            hoverPosition = pos;
            redraw();
        }
    }

    @FXML
    void handleBoardMouseExited(MouseEvent event) {
        if (hoverPosition != null) {
            hoverPosition = null;
            redraw();
        }
    }

    @FXML
    void handleBoardClick(MouseEvent event) {
        if (gameEnded) return;


        double pixelX = event.getX();
        double pixelY = event.getY();
        Position pos = toPosition(pixelX, pixelY);

        double exactX = padding + pos.x() * cellSize;
        double exactY = padding + pos.y() * cellSize;
        double distance = Math.hypot(pixelX - exactX, pixelY - exactY);
        if (distance > cellSize * 0.45) return;


        // 边界检查
        if (pos.x() < 0 || pos.x() >= BOARD_SIZE
                || pos.y() < 0 || pos.y() >= BOARD_SIZE) return;

        // 该位置已有棋子
        if (board[pos.y()][pos.x()] != 0) return;

        // 尝试落子（含提子 + 打劫检测 + 自杀检测）
        if (event.getButton() != MouseButton.PRIMARY) return;
        GoGameLogic.MoveResult result = GoGameLogic.tryPlaceStone(
                board, pos.x(), pos.y(), currentPlayer, koPoint);
        if (!result.legal) return;
        URL soundUrl = getClass().getResource("/wav/click.wav");

        if (soundUrl == null) {
            System.err.println("音效文件未找到，请将 click.wav 放到 resources 目录下！");
            return;
        }
        AudioClip clickSound = new AudioClip(soundUrl.toString());
        clickSound.setVolume(2.0);


        clickSound.play();


        // 更新游戏状态
        koPoint = result.koPoint;
        if (currentPlayer == 1) {
            blackCaptures += result.capturedStones.size();
        } else {
            whiteCaptures += result.capturedStones.size();
        }
        consecutivePasses = 0;
        deadStones.clear();
        scoringMode = false;
        territoryResult = null;

        redraw();
        updateLabels();

        // 切换玩家
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
        currentPlayerLabel.setText(currentPlayer == 1 ? "黑方" : "白方");
        statusLabel.setText("游戏进行中");
    }

    // 初始化

    @FXML
    void initialize() {
        assert currentPlayerLabel != null : "fx:id=\"currentPlayerLabel\" was not injected.";
        assert deadStoneButton != null : "fx:id=\"deadStoneButton\" was not injected.";
        assert statusLabel != null : "fx:id=\"statusLabel\" was not injected.";
        assert boardImageView != null : "fx:id=\"boardImageView\" was not injected.";
        assert boardCanvas != null : "fx:id=\"boardCanvas\" was not injected.";
        assert blackCapturesLabel != null : "fx:id=\"blackCapturesLabel\" was not injected.";
        assert whiteCapturesLabel != null : "fx:id=\"whiteCapturesLabel\" was not injected.";

        gc = boardCanvas.getGraphicsContext2D();

        imageSize = boardImageView.getFitWidth();
        padding = imageSize / 20.0;
        cellSize = (imageSize - 2 * padding) / (BOARD_SIZE - 1);

        redraw();
    }

    // 坐标转换


    private Position toPosition(double pixelX, double pixelY) {
        int x = (int) Math.round((pixelX - padding) / cellSize);
        int y = (int) Math.round((pixelY - padding) / cellSize);
        x = Math.max(0, Math.min(BOARD_SIZE - 1, x));
        y = Math.max(0, Math.min(BOARD_SIZE - 1, y));
        return new Position(x, y);
    }


    private double toPixelX(int x) {
        return padding + x * cellSize;
    }


    private double toPixelY(int y) {
        return padding + y * cellSize;
    }

    // 绘制棋盘

    private void drawBoard() {
        gc.setStroke(Color.BLACK);
        gc.setLineWidth(1);

        // 横线
        for (int i = 0; i < BOARD_SIZE; i++) {
            double y = toPixelY(i);
            gc.strokeLine(toPixelX(0), y, toPixelX(BOARD_SIZE - 1), y);
        }
        // 竖线
        for (int i = 0; i < BOARD_SIZE; i++) {
            double x = toPixelX(i);
            gc.strokeLine(x, toPixelY(0), x, toPixelY(BOARD_SIZE - 1));
        }

        // 9 个星位
        int[] stars = {3, 9, 15};
        double radius = cellSize * 0.2;
        gc.setFill(Color.BLACK);
        for (int sx : stars) {
            for (int sy : stars) {
                double px = toPixelX(sx);
                double py = toPixelY(sy);
                gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
            }
        }
    }

    private void drawStone(int x, int y, int player) {
        double px = toPixelX(x);
        double py = toPixelY(y);
        double radius = cellSize * 0.45;

        if (player == 1) { // 黑子
            gc.setFill(Color.BLACK);
            gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
        } else { // 白子
            gc.setFill(Color.WHITE);
            gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
            gc.setStroke(Color.BLACK);
            gc.setLineWidth(1);
            gc.strokeOval(px - radius, py - radius, radius * 2, radius * 2);
        }
    }

    private void drawDeadStoneMarker(int x, int y) {
        double px = toPixelX(x);
        double py = toPixelY(y);
        double r = cellSize * 0.38;
        // 半透明红色背景
        gc.setFill(Color.rgb(231, 76, 60, 0.25));
        gc.fillRect(px - r, py - r, r * 2, r * 2);
        // 红色 X 标记
        double xr = cellSize * 0.28;
        gc.setStroke(Color.rgb(231, 76, 60, 0.85));
        gc.setLineWidth(2.5);
        gc.strokeLine(px - xr, py - xr, px + xr, py + xr);
        gc.strokeLine(px + xr, py - xr, px - xr, py + xr);
    }

    private void drawGhostStone(int x, int y, int player) {
        double px = toPixelX(x);
        double py = toPixelY(y);
        double radius = cellSize * 0.45;

        if (player == 1) { // 黑子预览
            gc.setFill(Color.rgb(0, 0, 0, 0.35));
            gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
        } else { // 白子预览
            gc.setFill(Color.rgb(255, 255, 255, 0.35));
            gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
            gc.setStroke(Color.rgb(0, 0, 0, 0.35));
            gc.setLineWidth(1);
            gc.strokeOval(px - radius, py - radius, radius * 2, radius * 2);
        }
    }

    private void drawTerritoryMarker(int x, int y, boolean black) {
        double px = toPixelX(x);
        double py = toPixelY(y);
        double r = cellSize * 0.16;
        if (black) {
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
        } else {
            gc.setFill(Color.rgb(255, 255, 255, 0.85));
            gc.setStroke(Color.rgb(120, 120, 120, 0.6));
            gc.setLineWidth(0.8);
        }
        gc.fillRect(px - r, py - r, r * 2, r * 2);
        if (!black) {
            gc.strokeRect(px - r, py - r, r * 2, r * 2);
        }
    }

    private void redraw() {
        gc.clearRect(0, 0, boardCanvas.getWidth(), boardCanvas.getHeight());
        drawBoard();

        // 绘制领地标记（在棋子下方）
        if (scoringMode && territoryResult != null) {
            for (Position p : territoryResult.blackTerritory) {
                drawTerritoryMarker(p.x(), p.y(), true);
            }
            for (Position p : territoryResult.whiteTerritory) {
                drawTerritoryMarker(p.x(), p.y(), false);
            }
        }

        // 绘制棋子
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                if (board[row][col] != 0) {
                    drawStone(col, row, board[row][col]);
                }
            }
        }

        // 绘制半透明预览棋子（鼠标悬停时显示）
        if (!gameEnded && hoverPosition != null
                && board[hoverPosition.y()][hoverPosition.x()] == 0) {
            drawGhostStone(hoverPosition.x(), hoverPosition.y(), currentPlayer);
        }

        // 绘制死子标记（在棋子上方）
        for (Position p : deadStones) {
            drawDeadStoneMarker(p.x(), p.y());
        }
    }


    private void updateLabels() {
        blackCapturesLabel.setText(String.valueOf(blackCaptures));
        whiteCapturesLabel.setText(String.valueOf(whiteCaptures));
    }

    private void showManualScoreInput() {
        gameEnded = true;
        scoringMode = false;
        territoryResult = null;
        deadStones.clear();
        redraw();

        // 输入黑方得分
        TextInputDialog blackDialog = new TextInputDialog();
        blackDialog.setTitle("终局确认");
        blackDialog.setHeaderText("请输入黑方总目数（子数 + 空地）");
        blackDialog.setContentText("黑方得分:");
        blackDialog.getEditor().setPromptText("例如: 185");
        blackDialog.getDialogPane().setStyle("-fx-background-color: #ffffff;");
        blackDialog.getDialogPane().lookupButton(ButtonType.OK).setStyle(
                "-fx-font-size: 14px; -fx-background-color: #3498db; -fx-text-fill: white;");

        java.util.Optional<String> blackResult = blackDialog.showAndWait();
        if (blackResult.isEmpty()) {
            gameEnded = false;
            statusLabel.setText("游戏进行中");
            return;
        }

        double blackScore;
        try {
            blackScore = Double.parseDouble(blackResult.get().trim());
            if (blackScore < 0 || blackScore > 361 || blackResult.get().trim().isEmpty()) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            Alert errAlert = new Alert(Alert.AlertType.ERROR);
            errAlert.setTitle("输入错误");
            errAlert.setHeaderText("黑方得分不正确，请重新操作。");
            errAlert.showAndWait();
            gameEnded = false;
            statusLabel.setText("游戏进行中");
            return;
        }


        // 计算胜负结果
        double whiteScore = 361 - blackScore;
        String winner;
        if (blackScore >= 184.15) {
            winner = String.format("黑方胜 " + (blackScore - 184.25) + " 子");
        } else if (whiteScore >= 176.75) {
            winner = String.format("白方胜 " + (whiteScore - 176.75) + " 子");
        } else {
            winner = "平局";
        }

        statusLabel.setText("对局结束 — " + winner);

        // 显示最终结果
        Alert resultAlert = new Alert(Alert.AlertType.INFORMATION);
        resultAlert.setTitle("对局结果");
        resultAlert.setHeaderText(null);
        resultAlert.initStyle(StageStyle.UNDECORATED);

        Label titleLabel = new Label(winner);
        titleLabel.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Region separator = new Region();
        separator.setStyle("-fx-background-color: #bdc3c7; -fx-pref-height: 1;");
        separator.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(separator, Priority.ALWAYS);

        Label blackLabel = new Label(String.format("\u25CF 黑方: %.1f 子", blackScore));
        blackLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label whiteLabel = new Label(String.format("\u25CB 白方: %.1f 子", whiteScore));
        whiteLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #7f8c8d;");

        VBox content = new VBox(15);
        content.setPadding(new Insets(25));
        content.setStyle("-fx-background-color: #ffffff; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 20, 0, 0, 10); -fx-background-radius: 15;");
        content.getChildren().addAll(titleLabel, new HBox(15, separator), blackLabel, whiteLabel);

        resultAlert.getDialogPane().setContent(content);
        resultAlert.getDialogPane().getButtonTypes().setAll(ButtonType.OK);
        resultAlert.getDialogPane().lookupButton(ButtonType.OK).setStyle(
                "-fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 10 40; " +
                        "-fx-background-color: #3498db; -fx-text-fill: #ffffff; -fx-background-radius: 8;");
        resultAlert.getDialogPane().setStyle("-fx-background-color: transparent;");
        resultAlert.setGraphic(null);
        resultAlert.showAndWait();
    }
}
