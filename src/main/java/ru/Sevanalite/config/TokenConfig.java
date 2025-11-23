package ru.Sevanalite.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Component;

import java.io.*;
import java.util.Properties;


@Getter
@Setter
@Component
public class TokenConfig {

    private String vkToken;
    private String googleToken;
    private String spreadsheetId;
    private String sheetId;

    private final Properties properties = new Properties();
    private final File tokenFile;

    //
    public TokenConfig() {
        try {
            tokenFile = new File("tokens.properties");
            if (!tokenFile.exists()) { // Проверка наличия файла в корне
                try (InputStream file = getClass().getClassLoader().getResourceAsStream("tokens.properties")) {//получение шаблон из ресурсов
                    if (file != null) { //если получили шаблон
                        try (OutputStream outfile = new FileOutputStream(tokenFile)) { //запись и копирование информации из шаблона
                            file.transferTo(outfile);
                        }
                    }
                }
            }
            loadTokens();
        } catch (IOException e) {
            throw new RuntimeException("Не удалось загрузить токены", e);
        }
    }

    // Загрузка текущих настроек
    private void loadTokens() throws IOException {
        try (InputStream file = new FileInputStream(tokenFile)) {
            properties.load(file);
            vkToken = properties.getProperty("vk.token", "");
            googleToken = properties.getProperty("google.token", "");
            spreadsheetId = properties.getProperty("spreadsheet.id", "");
            sheetId = properties.getProperty("sheet.id", "");
        } catch (IOException e) {
            System.err.println("Ошибка загрузки токенов и настроек: " + e.getMessage());
        }
    }

    // Сохранение токенов и настроек в файле
    public void saveTokens() {
        try (OutputStream os = new FileOutputStream(tokenFile)) {
            properties.setProperty("vk.token", vkToken);
            properties.setProperty("google.token", googleToken);
            properties.setProperty("spreadsheet.id", spreadsheetId);
            properties.setProperty("sheet.id", sheetId);
            properties.store(os, "Updated tokens");
        } catch (IOException e) {
            System.err.println("Ошибка сохранения токенов и настроек: " + e.getMessage());
        }
    }

}
