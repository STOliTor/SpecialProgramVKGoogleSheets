package ru.Sevanalite.app;


import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import org.springframework.stereotype.Component;
import ru.Sevanalite.config.TokenConfig;

@Component
public class ConfigWindow {

    private final TokenConfig tokenConfig;

    public ConfigWindow(TokenConfig tokenConfig) {
        this.tokenConfig = tokenConfig;
    }

    public void open() {
        Stage stage = new Stage();
        stage.setTitle("Конфигурация токенов");

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(10));
        grid.setVgap(10);
        grid.setHgap(10);

        TextField vkField = new TextField();
        TextField tgField = new TextField();
        TextField okField = new TextField();
        TextField ggField = new TextField();

        // Кнопка "Текущая конфигурация"
        Button currentBtn = new Button("Текущая конфигурация");
        currentBtn.setOnAction(e -> {
            vkField.setText(tokenConfig.getVkToken());
            tgField.setText(tokenConfig.getTgToken());
            okField.setText(tokenConfig.getOkToken());
            ggField.setText(tokenConfig.getGoogleToken());
        });

        // Кнопка "Сохранить"
        Button saveBtn = new Button("Сохранить");
        saveBtn.setOnAction(e -> {
            tokenConfig.setVkToken(vkField.getText());
            tokenConfig.setTgToken(tgField.getText());
            tokenConfig.setOkToken(okField.getText());
            tokenConfig.setGoogleToken(ggField.getText());
            stage.close();
        });

        // Кнопка "Отмена"
        Button cancelBtn = new Button("Отмена");
        cancelBtn.setOnAction(e -> stage.close());

        // Размещаем элементы на GridPane
        grid.add(currentBtn, 0, 0, 2, 1);

        grid.add(vkField, 0, 1);
        grid.add(tgField, 0, 2);
        grid.add(okField, 0, 3);
        grid.add(ggField, 0, 4);

        grid.add(saveBtn, 0, 4);
        grid.add(cancelBtn, 1, 4);

        stage.setScene(new Scene(grid, 350, 250));
        stage.show();
    }
}
