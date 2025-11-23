package ru.Sevanalite.app;


import com.google.api.services.sheets.v4.model.ValueRange;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;
import ru.Sevanalite.config.TokenConfig;
import ru.Sevanalite.entity.RequestPost;
import ru.Sevanalite.service.GoogleSheetsService;
import ru.Sevanalite.service.RequestPostImp;
import ru.Sevanalite.service.ServiceVK;
import ru.Sevanalite.SevanaLiteApplication;

import java.io.*;
import java.util.ArrayList;
import java.util.List;


public class GoogleSheetsApp extends Application {

    private ConfigurableApplicationContext springContext;
    private RequestPostImp requestPostImp;
    private GoogleSheetsService googleSheetsService;
    private ServiceVK serviceVK;


    public GoogleSheetsApp() {
        // Конструктор оставляем пустым
    }

    private static final Logger log = LoggerFactory.getLogger(GoogleSheetsApp.class);

    @Override
    public void init() {
        // Получаем Spring контекст из главного класса
        this.springContext = SevanaLiteApplication.getContext();
        if (springContext != null) {
            this.requestPostImp = springContext.getBean(RequestPostImp.class);
            this.googleSheetsService = springContext.getBean(GoogleSheetsService.class);
            this.serviceVK = springContext.getBean(ServiceVK.class);
            log.info("Spring services initialized successfully");
        } else {
            log.error("Spring context is not available");
        }
    }

    @Override
    public void start(Stage primaryStage) throws Exception {

        try {
            if (requestPostImp == null || googleSheetsService == null || serviceVK == null) {
                showError("Не удалось инициализировать сервисы приложения");
                return;
            }
            primaryStage.show();
        } catch (Exception e) {
            throw e;
        }


        Button requestCreaterButton = new Button("Создать заявку");
        Button refreshDataButton = new Button("Обновить данные");
        Button districtSowingButton = new Button("Посевы по районам");
        Button configButton = new Button("Конфигурация");
        Button aboutButton = new Button("О программе");

        requestCreaterButton.setOnAction(e -> requestCreater(primaryStage));

        refreshDataButton.setOnAction(e -> onRefreshData(primaryStage));
        districtSowingButton.setOnAction(e -> openDistrictSowingWindow(primaryStage));
        configButton.setOnAction(e -> {
            TokenConfig tokenConfig = springContext.getBean(TokenConfig.class);
            openConfigWindow(primaryStage, tokenConfig);
        });
        aboutButton.setOnAction(e -> onAbout(primaryStage));

        VBox root = new VBox(15); // 15 — отступ между кнопками
        root.getChildren().addAll( refreshDataButton, configButton, aboutButton);
        root.setStyle("-fx-padding: 20; -fx-alignment: center;");
        // Создаём сцену
        Scene scene = new Scene(root, 600, 600);

        //иконка
        Image icon = new Image(getClass().getResourceAsStream("/icons/app_icon.png"));
        primaryStage.getIcons().add(icon);

        primaryStage.setTitle("Главное меню");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
    private void showError(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Ошибка");
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }


    private void requestCreater(Stage ownerStage) {
        Stage updateStage = new Stage();
        updateStage.setTitle("Создание заявки");

        try {
            Image updateIcon = new Image(getClass().getResourceAsStream("/icons/app_icon.png"));
            updateStage.getIcons().add(updateIcon);
        } catch (Exception e) {
            log.warn("Не удалось загрузить иконку приложения", e);
        }

        updateStage.initModality(Modality.WINDOW_MODAL);
        updateStage.initOwner(ownerStage);

        // Создаем элементы формы
        Label urlLabel = new Label("Введите ссылку заявки:");
        urlLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        TextField urlTextField = new TextField();
        urlTextField.setPromptText("https://vk.com/wall-203541226_16844");
        urlTextField.setPrefWidth(350);

        // Поля которые появятся после получения данных
        Label textLabel = new Label("Текст заявки:");
        textLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        textLabel.setVisible(false);

        TextArea textArea = new TextArea();
        textArea.setPromptText("Текст заявки будет автоматически заполнен...");
        textArea.setWrapText(true);
        textArea.setPrefRowCount(8); // Увеличиваем количество строк
        textArea.setPrefHeight(200); // Явно задаем высоту
        textArea.setVisible(false);

        Label themeLabel = new Label("Введите тему:");
        themeLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        themeLabel.setVisible(false);

        TextField themeTextField = new TextField();
        themeTextField.setPromptText("Введите тему заявки...");
        themeTextField.setVisible(false);

        // Индикатор загрузки
        ProgressIndicator progressIndicator = new ProgressIndicator();
        progressIndicator.setVisible(false);
        progressIndicator.setPrefSize(20, 20);

        Button getDataButton = new Button("Получить данные");
        getDataButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold;");
        getDataButton.setPrefWidth(150);

        Button cancelButton = new Button("Отмена");
        cancelButton.setStyle("-fx-background-color: #f44336; -fx-text-fill: white;");
        cancelButton.setPrefWidth(100);
        cancelButton.setOnAction(e -> updateStage.close());

        // Обработчик для кнопки "Получить данные"
        getDataButton.setOnAction(e -> {
            String url = urlTextField.getText().trim();

            if (url.isEmpty()) {
                showAlert("Предупреждение", "Введите ссылку заявки");
                urlTextField.requestFocus();
                return;
            }

            if (!isValidVkUrl(url)) {
                showAlert("Ошибка", "Неверный формат VK ссылки. Пример: https://vk.com/wall-203541226_16844");
                urlTextField.requestFocus();
                return;
            }

            // Блокируем UI на время обработки
            setUiLoadingState(true, getDataButton, progressIndicator);

            // Запускаем в отдельном потоке чтобы не блокировать UI
            new Thread(() -> {
                try {
                    Platform.runLater(() -> progressIndicator.setVisible(true));
                    RequestPost requestPost = serviceVK.processVK(url);

                    Platform.runLater(() -> {
                        // Показываем дополнительные поля после успешного получения данных
                        showAdditionalFields(textLabel, textArea, themeLabel, themeTextField);

                        // Заполняем поля данными из RequestPost
                        if (requestPost != null && requestPost.getText() != null) {
                            textArea.setText(requestPost.getText());
                        } else {
                            textArea.setText("Не удалось получить текст заявки");
                        }

                        // Автоматически генерируем тему на основе текста
                        if (requestPost != null && requestPost.getText() != null) {
                            String autoTheme = generateThemeFromText(requestPost.getText());
                            themeTextField.setText(autoTheme);
                        }

                        showAlert("Успех", "Данные успешно получены по ссылке: " + url);
                        setUiLoadingState(false, getDataButton, progressIndicator);

                        // Прокручиваем к новым полям
                        textArea.requestFocus();
                    });

                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        log.error("Ошибка при обработке VK ссылки: {}", url, ex);
                        showAlert("Ошибка", "Не удалось получить данные: " + ex.getMessage());
                        setUiLoadingState(false, getDataButton, progressIndicator);
                    });
                }
            }).start();
        });

        // Обработчик нажатия Enter в текстовом поле
        urlTextField.setOnAction(e -> getDataButton.fire());

        // Создаем контейнер для кнопок с индикатором загрузки
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);
        buttonBox.getChildren().addAll(progressIndicator, getDataButton, cancelButton);

        // Добавляем подсказку
        Label hintLabel = new Label("Пример: https://vk.com/wall-203541226_16844");
        hintLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #666;");
        hintLabel.setPadding(new Insets(-5, 0, 0, 0));

        // Основной layout
        VBox layout = new VBox(12);
        layout.setPadding(new Insets(20));
        layout.getChildren().addAll(
                urlLabel,
                urlTextField,
                hintLabel,
                new Separator(),
                textLabel,
                textArea,
                themeLabel,
                themeTextField,
                new Separator(),
                buttonBox
        );

        Scene scene = new Scene(layout, 1000, 1000); // Увеличил высоту для новых полей
        updateStage.setScene(scene);

        // Устанавливаем фокус на текстовое поле при открытии окна
        updateStage.setOnShown(e -> urlTextField.requestFocus());

        updateStage.show();
    }

    // Метод для показа дополнительных полей после получения данных
    private void showAdditionalFields(Label textLabel, TextArea textArea, Label themeLabel, TextField themeTextField) {
        textLabel.setVisible(true);
        textArea.setVisible(true);
        themeLabel.setVisible(true);
        themeTextField.setVisible(true);
    }

    // Метод для установки состояния загрузки UI
    private void setUiLoadingState(boolean loading, Button getDataButton, ProgressIndicator progressIndicator) {
        getDataButton.setDisable(loading);
        progressIndicator.setVisible(loading);
        if (loading) {
            getDataButton.setText("Получение...");
        } else {
            getDataButton.setText("Получить данные");
        }
    }

    // Метод для генерации темы на основе текста (упрощенная версия)
    private String generateThemeFromText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Тема не указана";
        }

        // Берем первые 50 символов или до первого переноса строки
        String shortText = text.length() > 50 ? text.substring(0, 50) + "..." : text;
        shortText = shortText.split("\n")[0]; // Берем только первую строку

        return shortText.trim();
    }

    // Метод валидации VK URL
    private boolean isValidVkUrl(String url) {
        return url != null && (url.contains("vk.com/wall") || url.contains("vk.com/public"));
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

            if (requestPostImp == null || googleSheetsService == null) {
                // Пытаемся получить бины из Spring контекста
                if (springContext != null) {
                    this.requestPostImp = springContext.getBean(RequestPostImp.class);
                    this.googleSheetsService = springContext.getBean(GoogleSheetsService.class);
                }

                // Если все еще null, показываем ошибку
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
            showAlert("Успех", "Данные обновлены для номеров с " + start + " по " + end);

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
        TextField tgField = new TextField(tokenConfig.getTgToken());
        TextField okField = new TextField(tokenConfig.getOkToken());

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
                // ✅ выводим путь к выбранному файлу
                selectedFileLabel.setText("Выбран файл: " + file.getAbsolutePath());
            }
        });

        Button saveBtn = new Button("Сохранить");
        Button cancelBtn = new Button("Отмена");
        Button currentBtn = new Button("Текущая конфигурация");

        saveBtn.setOnAction(e -> {
            tokenConfig.setVkToken(vkField.getText());
            tokenConfig.setTgToken(tgField.getText());
            tokenConfig.setOkToken(okField.getText());
            tokenConfig.setGoogleToken(ggPathField.getText());
            tokenConfig.setSpreadsheetId(spreadsheetIdField.getText());  // Сохраняем ID таблицы
            tokenConfig.setSheetId(sheetIdField.getText());  // Сохраняем ID листа
            tokenConfig.saveTokens();
            stage.close();
        });

        cancelBtn.setOnAction(e -> stage.close());

        currentBtn.setOnAction(e -> {
            vkField.setText(tokenConfig.getVkToken());
            tgField.setText(tokenConfig.getTgToken());
            okField.setText(tokenConfig.getOkToken());
            ggPathField.setText(tokenConfig.getGoogleToken());
            spreadsheetIdField.setText(tokenConfig.getSpreadsheetId());
            sheetIdField.setText(tokenConfig.getSheetId());
            selectedFileLabel.setText("Текущий файл: " + tokenConfig.getGoogleToken());
        });

        VBox layout = new VBox(10,
                new Label("VK Token:"), vkField,
                new Label("TG Token:"), tgField,
                new Label("OK Token:"), okField,
                new Label("Путь к JSON-файлу Google API:"), googlePathRow,
                selectedFileLabel,
                new Label("ID таблицы:"), spreadsheetIdField,
                new Label("ID листа:"), sheetIdField,
                new HBox(10, saveBtn, cancelBtn, currentBtn)  // без browseBtn!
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

        // Элементы окна
        Label label = new Label("Данная программа поставляется \nна правах \"как есть\" и поддерживается святым духом \nРазработчик: STOliTor  \nВерсия: 1.0.1В" );
        label.setWrapText(true);
        label.setAlignment(javafx.geometry.Pos.CENTER);
        label.setStyle("-fx-text-alignment: center;");
        Button okButton = new Button("ОК");
        okButton.setOnAction(e -> aboutStage.close());

        // Размещение
        VBox layout = new VBox(15, label, okButton);
        layout.setStyle("-fx-padding: 20; -fx-alignment: center;");

        Scene scene = new Scene(layout, 350, 250);
        aboutStage.setScene(scene);
        aboutStage.showAndWait();
    }




    private void openDistrictSowingWindow(Stage ownerStage) {
        Stage districtStage = new Stage();
        districtStage.setTitle("Посевы по районам");

        try {
            Image icon = new Image(getClass().getResourceAsStream("/icons/app_icon.png"));
            districtStage.getIcons().add(icon);
        } catch (Exception e) {
            log.warn("Не удалось загрузить иконку приложения", e);
        }

        districtStage.initModality(Modality.WINDOW_MODAL);
        districtStage.initOwner(ownerStage);

        // Создаем элементы управления
        Button createNewButton = new Button("Создать новый файл");
        Button loadButton = new Button("Загрузить из CSV");
        Button saveButton = new Button("Сохранить в CSV");
        Button editButton = new Button("Редактировать данные");

        createNewButton.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white;");
        loadButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
        saveButton.setStyle("-fx-background-color: #FF9800; -fx-text-fill: white;");
        editButton.setStyle("-fx-background-color: #9C27B0; -fx-text-fill: white;");

        // Таблица для отображения данных
        TableView<DistrictData> tableView = new TableView<>();
        setupTableView(tableView);

        // Обработчики кнопок
        createNewButton.setOnAction(e -> createNewDistrictData(tableView));
        loadButton.setOnAction(e -> loadFromCsv(tableView));
        saveButton.setOnAction(e -> saveToCsv(tableView));
        editButton.setOnAction(e -> editSelectedRow(tableView));

        // Layout
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER);
        buttonBox.getChildren().addAll(createNewButton, loadButton, saveButton, editButton);

        VBox layout = new VBox(15);
        layout.setPadding(new Insets(20));
        layout.getChildren().addAll(buttonBox, tableView);

        Scene scene = new Scene(layout, 1000, 700);
        districtStage.setScene(scene);
        districtStage.show();
    }

    // Класс для хранения данных о районах
    public static class DistrictData {
        private String district;
        private String name;
        private String type;
        private String url;
        private Integer audience;
        private Integer cost;
        private Integer districtTotal;

        public DistrictData() {}

        public DistrictData(String district, String name, String type, String url,
                            Integer audience, Integer cost, Integer districtTotal) {
            this.district = district;
            this.name = name;
            this.type = type;
            this.url = url;
            this.audience = audience;
            this.cost = cost;
            this.districtTotal = districtTotal;
        }

        // Геттеры и сеттеры
        public String getDistrict() { return district; }
        public void setDistrict(String district) { this.district = district; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }

        public Integer getAudience() { return audience; }
        public void setAudience(Integer audience) { this.audience = audience; }

        public Integer getCost() { return cost; }
        public void setCost(Integer cost) { this.cost = cost; }

        public Integer getDistrictTotal() { return districtTotal; }
        public void setDistrictTotal(Integer districtTotal) { this.districtTotal = districtTotal; }
    }

    // Настройка таблицы
    private void setupTableView(TableView<DistrictData> tableView) {
        // Столбец района
        TableColumn<DistrictData, String> districtCol = new TableColumn<>("ПОСЕВЫ ПО РАЙОНАМ");
        districtCol.setCellValueFactory(new PropertyValueFactory<>("district"));
        districtCol.setPrefWidth(200);

        // Столбец названия
        TableColumn<DistrictData, String> nameCol = new TableColumn<>("Название");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(200);

        // Столбец типа
        TableColumn<DistrictData, String> typeCol = new TableColumn<>("Тип");
        typeCol.setCellValueFactory(new PropertyValueFactory<>("type"));
        typeCol.setPrefWidth(80);

        // Столбец ссылки
        TableColumn<DistrictData, String> urlCol = new TableColumn<>("Ссылка");
        urlCol.setCellValueFactory(new PropertyValueFactory<>("url"));
        urlCol.setPrefWidth(200);

        // Столбец аудитории
        TableColumn<DistrictData, Integer> audienceCol = new TableColumn<>("Аудитория");
        audienceCol.setCellValueFactory(new PropertyValueFactory<>("audience"));
        audienceCol.setPrefWidth(100);

        // Столбец стоимости
        TableColumn<DistrictData, Integer> costCol = new TableColumn<>("Стоимость");
        costCol.setCellValueFactory(new PropertyValueFactory<>("cost"));
        costCol.setPrefWidth(100);

        // Столбец суммы по району
        TableColumn<DistrictData, Integer> totalCol = new TableColumn<>("Сумма (для района)");
        totalCol.setCellValueFactory(new PropertyValueFactory<>("districtTotal"));
        totalCol.setPrefWidth(120);

        tableView.getColumns().addAll(districtCol, nameCol, typeCol, urlCol, audienceCol, costCol, totalCol);
    }

    // Создание новых данных по образцу
    private void createNewDistrictData(TableView<DistrictData> tableView) {
        List<DistrictData> sampleData = createSampleData();
        tableView.getItems().setAll(sampleData);
        showAlert("Успех", "Создан новый файл с примером данных");
    }

    // Пример данных на основе вашего скриншота
    private List<DistrictData> createSampleData() {
        List<DistrictData> data = new ArrayList<>();

        // Адмиралтейский район
        data.add(new DistrictData("Адмиралтейский район", "", "", "", null, null, null));
        data.add(new DistrictData("", "Наш Адмиралтейский ВК", "ВК", "https://vk.com/nash_admiraltey", 3127, 330, null));
        data.add(new DistrictData("", "Адмиралтейский в курсе ВК", "ВК", "https://vk.com/weknowcolonei", 10462, 1800, 2130));

        // Василеостровский район
        data.add(new DistrictData("Василеостровский район", "", "", "", null, null, null));
        data.add(new DistrictData("", "Василеостровский СПБ Подсл", "ВК", "https://vk.com/public19431343", 11171, 990, null));
        data.add(new DistrictData("", "Соседи с Васильевского ВК", "ВК", "https://vk.com/vasileostrovsky", 6420, 990, null));
        data.add(new DistrictData("", "Беседка Василеостровского В", "ВК", "https://vk.com/chatlovers", 12734, 1800, 3780));

        // Выборгский район
        data.add(new DistrictData("Выборгский район", "", "", "", null, null, null));
        data.add(new DistrictData("", "Наш дом – Выборгский район", "ВК", "https://vk.com/our_home_vybd", 5937, 660, null));
        data.add(new DistrictData("", "Соседи Выборгского района Е", "ВК", "https://vk.com/vbg_neiqhbourg", 26041, 1800, 2460));

        // Калининский район
        data.add(new DistrictData("Калининский район", "", "", "", null, null, null));
        data.add(new DistrictData("", "Живем в Калининском! ВК", "ВК", "https://vk.com/kalininsky_s_p", 7606, 660, null));
        data.add(new DistrictData("", "Жители Калининского района", "ВК", "https://vk.com/kalina_people", 20501, 1870, 2530));

        // Кировский район
        data.add(new DistrictData("Кировский район", "", "", "", null, null, null));
        data.add(new DistrictData("", "Мой Кировский ВК", "ВК", "https://vk.com/my_kirovsky", 6131, 560, null));
        data.add(new DistrictData("", "Мы живем в Кировском район", "ВК", "https://vk.com/zhivem_v_kirovs", 18039, 1800, null));
        data.add(new DistrictData("", "Подслушано в Кировском рай", "ВК", "https://vk.com/podslushano_kij", 24106, 1650, 4010));

        return data;
    }

    // Загрузка из CSV
    private void loadFromCsv(TableView<DistrictData> tableView) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Загрузить CSV файл");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("CSV файлы", "*.csv")
        );

        File file = fileChooser.showOpenDialog(tableView.getScene().getWindow());
        if (file != null) {
            try {
                List<DistrictData> data = loadDistrictDataFromCsv(file);
                tableView.getItems().setAll(data);
                showAlert("Успех", "Данные загружены из: " + file.getName());
            } catch (IOException e) {
                showAlert("Ошибка", "Не удалось загрузить файл: " + e.getMessage());
            }
        }
    }

    // Сохранение в CSV
    private void saveToCsv(TableView<DistrictData> tableView) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Сохранить в CSV");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("CSV файлы", "*.csv")
        );
        fileChooser.setInitialFileName("посевы_по_районам.csv");

        File file = fileChooser.showSaveDialog(tableView.getScene().getWindow());
        if (file != null) {
            try {
                saveDistrictDataToCsv(tableView.getItems(), file);
                showAlert("Успех", "Данные сохранены в: " + file.getName());
            } catch (IOException e) {
                showAlert("Ошибка", "Не удалось сохранить файл: " + e.getMessage());
            }
        }
    }

    // Обновленный метод загрузки из File
    private List<DistrictData> loadDistrictDataFromCsv(File file) throws IOException {
        List<DistrictData> data = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            String currentDistrict = "";
            boolean isFirstLine = true;

            while ((line = reader.readLine()) != null) {
                // Пропускаем заголовок CSV
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }

                String[] values = parseCsvLine(line);
                DistrictData districtData = parseDistrictDataFromCsv(values, currentDistrict);

                if (districtData != null) {
                    // Обновляем текущий район если это заголовок
                    if (!values[0].isEmpty() && values[1].isEmpty()) {
                        currentDistrict = values[0];
                    }
                    data.add(districtData);
                }
            }
        }

        return data;
    }

    // Обновленный метод загрузки из InputStream
    private List<DistrictData> loadDistrictDataFromCsv(InputStream inputStream) throws IOException {
        List<DistrictData> data = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            String currentDistrict = "";
            boolean isFirstLine = true;

            while ((line = reader.readLine()) != null) {
                // Пропускаем заголовок CSV
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }

                String[] values = parseCsvLine(line);
                DistrictData districtData = parseDistrictDataFromCsv(values, currentDistrict);

                if (districtData != null) {
                    // Обновляем текущий район если это заголовок
                    if (!values[0].isEmpty() && values[1].isEmpty()) {
                        currentDistrict = values[0];
                    }
                    data.add(districtData);
                }
            }
        }

        return data;
    }

    // Добавьте этот метод в класс GoogleSheetsApp
    private DistrictData parseDistrictDataFromCsv(String[] values, String currentDistrict) {
        if (values.length < 7) {
            return null;
        }

        DistrictData districtData = new DistrictData();

        // Определяем тип строки
        if (!values[0].isEmpty() && (values[1].isEmpty() || values[1].trim().isEmpty())) {
            // Это заголовок района - строка с названием района
            districtData.setDistrict(values[0]);
            districtData.setName("");
            districtData.setType("");
            districtData.setUrl("");
            districtData.setAudience(null);
            districtData.setCost(null);
            districtData.setDistrictTotal(null);
        } else {
            // Это строка с данными
            districtData.setDistrict(currentDistrict);
            districtData.setName(values[1] != null ? values[1].trim() : "");
            districtData.setType(values[2] != null ? values[2].trim() : "");
            districtData.setUrl(values[3] != null ? values[3].trim() : "");

            // Парсим числовые значения
            try {
                districtData.setAudience(values[4] != null && !values[4].trim().isEmpty() ?
                        Integer.parseInt(values[4].trim()) : null);
            } catch (NumberFormatException e) {
                districtData.setAudience(null);
            }

            try {
                districtData.setCost(values[5] != null && !values[5].trim().isEmpty() ?
                        Integer.parseInt(values[5].trim()) : null);
            } catch (NumberFormatException e) {
                districtData.setCost(null);
            }

            try {
                districtData.setDistrictTotal(values[6] != null && !values[6].trim().isEmpty() ?
                        Integer.parseInt(values[6].trim()) : null);
            } catch (NumberFormatException e) {
                districtData.setDistrictTotal(null);
            }
        }

        return districtData;
    }




    // Метод сохранения данных в CSV
    private void saveDistrictDataToCsv(List<DistrictData> data, File file) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
            // Заголовок CSV
            writer.println("Район,Название,Тип,Ссылка,Аудитория,Стоимость,Сумма (для района)");

            for (DistrictData item : data) {
                writer.printf("%s,%s,%s,%s,%s,%s,%s%n",
                        escapeCsv(item.getDistrict() != null ? item.getDistrict() : ""),
                        escapeCsv(item.getName() != null ? item.getName() : ""),
                        escapeCsv(item.getType() != null ? item.getType() : ""),
                        escapeCsv(item.getUrl() != null ? item.getUrl() : ""),
                        item.getAudience() != null ? item.getAudience().toString() : "",
                        item.getCost() != null ? item.getCost().toString() : "",
                        item.getDistrictTotal() != null ? item.getDistrictTotal().toString() : ""
                );
            }
        }
    }

    // Редактирование выбранной строки
    private void editSelectedRow(TableView<DistrictData> tableView) {
        DistrictData selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Предупреждение", "Выберите строку для редактирования");
            return;
        }

        openEditDialog(selected, tableView);
    }

    // Диалог редактирования
    private void openEditDialog(DistrictData data, TableView<DistrictData> tableView) {
        Stage editStage = new Stage();
        editStage.setTitle("Редактирование данных");
        editStage.initModality(Modality.WINDOW_MODAL);
        editStage.initOwner(tableView.getScene().getWindow());

        TextField districtField = new TextField(data.getDistrict());
        TextField nameField = new TextField(data.getName());
        TextField typeField = new TextField(data.getType());
        TextField urlField = new TextField(data.getUrl());
        TextField audienceField = new TextField(data.getAudience() != null ? data.getAudience().toString() : "");
        TextField costField = new TextField(data.getCost() != null ? data.getCost().toString() : "");
        TextField totalField = new TextField(data.getDistrictTotal() != null ? data.getDistrictTotal().toString() : "");

        Button saveButton = new Button("Сохранить");
        Button cancelButton = new Button("Отмена");

        saveButton.setOnAction(e -> {
            try {
                data.setDistrict(districtField.getText());
                data.setName(nameField.getText());
                data.setType(typeField.getText());
                data.setUrl(urlField.getText());
                data.setAudience(audienceField.getText().isEmpty() ? null : Integer.parseInt(audienceField.getText()));
                data.setCost(costField.getText().isEmpty() ? null : Integer.parseInt(costField.getText()));
                data.setDistrictTotal(totalField.getText().isEmpty() ? null : Integer.parseInt(totalField.getText()));

                tableView.refresh();
                editStage.close();
                showAlert("Успех", "Данные обновлены");
            } catch (NumberFormatException ex) {
                showAlert("Ошибка", "Введите корректные числовые значения");
            }
        });

        cancelButton.setOnAction(e -> editStage.close());

        VBox layout = new VBox(10,
                new Label("Район:"), districtField,
                new Label("Название:"), nameField,
                new Label("Тип:"), typeField,
                new Label("Ссылка:"), urlField,
                new Label("Аудитория:"), audienceField,
                new Label("Стоимость:"), costField,
                new Label("Сумма по району:"), totalField,
                new HBox(10, saveButton, cancelButton)
        );
        layout.setPadding(new Insets(15));

        Scene scene = new Scene(layout, 400, 500);
        editStage.setScene(scene);
        editStage.show();
    }

    // Вспомогательные методы для работы с CSV (добавьте их в класс)
    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private String[] parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder field = new StringBuilder();

        for (char c : line.toCharArray()) {
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                values.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        values.add(field.toString());
        return values.toArray(new String[0]);
    }
}
