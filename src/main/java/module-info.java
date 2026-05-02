module cn.gcte.weiqibox.weiqi {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires javafx.media;


    opens image;
    opens cn.gcte.weiqibox.weiqi.ui to javafx.graphics, javafx.fxml;

    exports cn.gcte.weiqibox.weiqi;
    opens cn.gcte.weiqibox.weiqi to javafx.fxml, javafx.graphics;

}