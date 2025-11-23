package ru.Sevanalite.app;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.springframework.context.ConfigurableApplicationContext;
import ru.Sevanalite.config.TokenConfig;
import ru.Sevanalite.entity.RequestPost;
import ru.Sevanalite.service.GoogleSheetsService;
import ru.Sevanalite.service.RequestPostImp;
import ru.Sevanalite.service.ServiceVK;
import ru.Sevanalite.SevanaLiteApplication;

import java.io.*;
import java.util.List;


public class GoogleSheetsApp extends Application {

    private ConfigurableApplicationContext springContext;
    private RequestPostImp requestPostImp;
    private GoogleSheetsService googleSheetsService;
    private ServiceVK serviceVK;

    public GoogleSheetsApp() {
    }

    @Override
    public void init() {
        // Получаем Spring контекст из главного класса
        this.springContext = SevanaLiteApplication.getContext();
        if (springContext != null) {
            this.requestPostImp = springContext.getBean(RequestPostImp.class);
            this.googleSheetsService = springContext.getBean(GoogleSheetsService.class);
            this.serviceVK = springContext.getBean(ServiceVK.class);
        }
    }

    @Override
    public void start(Stage primaryStage) throws Exception {

        Button refreshDataButton = new Button("Обновить данные");
        Button configButton = new Button("Конфигурация");
        Button aboutButton = new Button("О программе");

        refreshDataButton.setOnAction(e -> onRefreshData(primaryStage));
        configButton.setOnAction(e -> {
            TokenConfig tokenConfig = springContext.getBean(TokenConfig.class);
            openConfigWindow(primaryStage, tokenConfig);
        });
        aboutButton.setOnAction(e -> onAbout(primaryStage));

        VBox root = new VBox(15);
        root.getChildren().addAll( refreshDataButton, configButton, aboutButton);
        root.setStyle("-fx-padding: 20; -fx-alignment: center;");
        Scene scene = new Scene(root, 600, 600);

        //иконка приложения
        Image icon = new Image(getClass().getResourceAsStream("/icons/app_icon.png"));
        primaryStage.getIcons().add(icon);

        primaryStage.setTitle("Главное меню");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void onRefreshData(Stage ownerStage) {
        Stage updateStage = new Stage();
        updateStage.setTitle("Обновление данных таблицы");

        Image updateIcon = new Image(getClass().getResourceAsStream("/icons/app_icon.png"));
        updateStage.getIcons().add(updateIcon);

        updateStage.initModality(Modality.WINDOW_MODAL);
        updateStage.initOwner(ownerStage);

        TextField startNumberField = new TextField();
        startNumberField.setPromptText("Начальный номер");

        TextField endNumberField = new TextField();
        endNumberField.setPromptText("Конечный номер");

        // Кнопка для проверки номеров
        Button checkButton = new Button("Проверить номера");

        Button updateButton = new Button("Обновить данные");
        updateButton.setDisable(true); // Кнопка будет неактивной до проверки номеров

        checkButton.setOnAction(e -> onCheckNumbers(startNumberField, endNumberField, checkButton, updateButton));

        updateButton.setOnAction(e -> onUpdateData(startNumberField, endNumberField));

        // Кнопка для отмены
        Button cancelButton = new Button("Отмена");
        cancelButton.setOnAction(e -> updateStage.close());

        // Компонуем элементы в layout
        VBox layout = new VBox(10,
                new Label("Начальный номер:"), startNumberField,
                new Label("Конечный номер:"), endNumberField,
                checkButton, updateButton, cancelButton);
        layout.setPadding(new Insets(15));

        // Создаем сцену и показываем окно
        Scene scene = new Scene(layout, 400, 300);
        updateStage.setScene(scene);
        updateStage.show();
    }

    private void onUpdateData(TextField startNumberField, TextField endNumberField) {
        try {
            // Получаем начальный и конечный номера
            int start = Integer.parseInt(startNumberField.getText());
            int end = Integer.parseInt(endNumberField.getText());

            if (requestPostImp == null || googleSheetsService == null) {// Проверка сервисов
                if (springContext != null) {
                    this.requestPostImp = springContext.getBean(RequestPostImp.class);
                    this.googleSheetsService = springContext.getBean(GoogleSheetsService.class);
                }

                if (requestPostImp == null) {
                    showAlert("Ошибка", "Сервисы не инициализированы. Перезапустите приложение.");
                    return;
                }
            }

            // Создаем экземпляр GoogleSheetsService
            GoogleSheetsService googleSheetsService = new GoogleSheetsService();

            // Получаем ссылки из таблицы Google Sheets
            List<String> postLinks = googleSheetsService.getPostLinks(start, end);

            // Создаем строку с ссылками для вывода в окне
            StringBuilder linksMessage = new StringBuilder("Найдено " + postLinks.size() + " ссылок:\n");

            // Добавляем каждую ссылку в сообщение
            for (String link : postLinks) {
                linksMessage.append(link).append("\n");
            }

            // Отображаем окно с найденными ссылками
            showAlert("Полученные ссылки", linksMessage.toString());

            // Используем метод processLinks для обработки полученных ссылок
            List<RequestPost> requestPosts = requestPostImp.processLinks(postLinks, start, end);

            // Обновляем данные в таблице
            googleSheetsService.updateDataInSheet(requestPosts, start, end);

            // Показываем сообщение об успешном обновлении данных
            showAlert("Успешно!", "Данные обновлены для номеров с " + start + " по " + end);

        } catch (Exception e) {
            showAlert("Ошибка", "Произошла ошибка при обновлении данных: " + e.getMessage());
        }
    }

    // кнопка для проверки корректности номеров
    private void onCheckNumbers(TextField startNumberField, TextField endNumberField, Button checkButton, Button updateButton) {
        String start = startNumberField.getText();
        String end = endNumberField.getText();

        if (isValidNumbers(start, end) && googleSheetsService.checkNumbers(start, end) ) {

            updateButton.setDisable(false);
            showAlert("Проверка завершена", "Номера корректны. Вы можете обновить данные.");
        } else {
            // Если номера некорректны
            showAlert("Ошибка ввода", "Пожалуйста, введите корректные числа.");
            updateButton.setDisable(true); // Оставляем кнопку "Обновить данные" неактивной
        }
    }

    // Первичная валидация номеров
    private boolean isValidNumbers(String start, String end) {
        try {
            int startNum = Integer.parseInt(start);
            int endNum = Integer.parseInt(end);

            return startNum > 0 && endNum > 0 && startNum <= endNum;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // Метод для отображения сообщений
    private void showAlert(String title, String message) {
        Stage alertStage = new Stage();
        alertStage.initModality(Modality.APPLICATION_MODAL);
        alertStage.setTitle(title);

        Label messageLabel = new Label(message);
        Button okButton = new Button("OK");

        okButton.setOnAction(e -> alertStage.close());

        VBox vbox = new VBox(10, messageLabel, okButton);
        vbox.setSpacing(10);
        vbox.setPadding(new Insets(10));

        Scene scene = new Scene(vbox, 300, 150);
        alertStage.setScene(scene);
        alertStage.showAndWait();
    }

    // Окно настройки токенов
    private void openConfigWindow(Stage ownerStage, TokenConfig tokenConfig) {
        Stage stage = new Stage();
        stage.setTitle("Настройки токенов");

        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(ownerStage);

        TextField vkField = new TextField(tokenConfig.getVkToken());

        TextField ggPathField = new TextField(tokenConfig.getGoogleToken());
        ggPathField.setPromptText("Укажите путь к JSON-файлу сервисного аккаунта");

        TextField spreadsheetIdField = new TextField(tokenConfig.getSpreadsheetId());
        TextField sheetIdField = new TextField(tokenConfig.getSheetId());

        Button browseBtn = new Button("Выбрать файл...");

        HBox googlePathRow = new HBox(5);
        googlePathRow.setPadding(new Insets(0, 0, 0, 0));
        HBox.setHgrow(ggPathField, Priority.ALWAYS);
        ggPathField.setMaxWidth(Double.MAX_VALUE);
        googlePathRow.getChildren().addAll(ggPathField, browseBtn);

        Label selectedFileLabel = new Label();
        if (!ggPathField.getText().isEmpty()) {
            selectedFileLabel.setText("Текущий файл: " + ggPathField.getText());
        }


        browseBtn.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Выберите JSON-файл сервисного аккаунта");
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("JSON файлы", "*.json")
            );
            File file = fileChooser.showOpenDialog(stage);
            if (file != null) {
                ggPathField.setText(file.getAbsolutePath());
                selectedFileLabel.setText("Выбран файл: " + file.getAbsolutePath());
            }
        });

        Button saveBtn = new Button("Сохранить");
        Button cancelBtn = new Button("Отмена");
        Button currentBtn = new Button("Текущая конфигурация");

        saveBtn.setOnAction(e -> {
            tokenConfig.setVkToken(vkField.getText());
            tokenConfig.setGoogleToken(ggPathField.getText());
            tokenConfig.setSpreadsheetId(spreadsheetIdField.getText());
            tokenConfig.setSheetId(sheetIdField.getText());
            tokenConfig.saveTokens();
            stage.close();
        });

        cancelBtn.setOnAction(e -> stage.close());

        currentBtn.setOnAction(e -> {
            vkField.setText(tokenConfig.getVkToken());
            ggPathField.setText(tokenConfig.getGoogleToken());
            spreadsheetIdField.setText(tokenConfig.getSpreadsheetId());
            sheetIdField.setText(tokenConfig.getSheetId());
            selectedFileLabel.setText("Текущий файл: " + tokenConfig.getGoogleToken());
        });

        VBox layout = new VBox(10,
                new Label("VK Token:"), vkField,
                new Label("Путь к JSON-файлу Google API:"), googlePathRow,
                selectedFileLabel,
                new Label("ID таблицы:"), spreadsheetIdField,
                new Label("ID листа:"), sheetIdField,
                new HBox(10, saveBtn, cancelBtn, currentBtn)
        );
        layout.setPadding(new Insets(15));

        Scene scene = new Scene(layout, 550, 500);
        stage.setScene(scene);
        stage.show();
    }

    // Окно о программе
    private void onAbout(Stage ownerStage) {
        Stage aboutStage = new Stage();
        aboutStage.initModality(Modality.WINDOW_MODAL);
        aboutStage.initOwner(ownerStage);
        aboutStage.setTitle("О программе");

        Label label = new Label("Данная программа поставляется \nна правах \"как есть\" и не поддерживается \nРазработчик: STOliTor  \nВерсия: 1.0.3В" );
        label.setWrapText(true);
        label.setAlignment(javafx.geometry.Pos.CENTER);
        label.setStyle("-fx-text-alignment: center;");
        Button okButton = new Button("ОК");
        okButton.setOnAction(e -> aboutStage.close());

        VBox layout = new VBox(15, label, okButton);
        layout.setStyle("-fx-padding: 20; -fx-alignment: center;");

        Scene scene = new Scene(layout, 350, 250);
        aboutStage.setScene(scene);
        aboutStage.showAndWait();
    }


}
