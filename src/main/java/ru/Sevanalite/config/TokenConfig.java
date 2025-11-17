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
    private String tgToken;
    private String okToken;
    private String googleToken;

    private final Properties properties = new Properties();
    private final File tokenFile;

    public TokenConfig() {
        try {
            // Получаем файл из ресурсов и создаем копию в рабочей папке, чтобы можно было писать
            tokenFile = new File("tokens.properties");
            if (!tokenFile.exists()) {
                try (InputStream is = getClass().getClassLoader().getResourceAsStream("tokens.properties")) {
                    if (is != null) {
                        try (OutputStream os = new FileOutputStream(tokenFile)) {
                            is.transferTo(os);
                        }
                    }
                }
            }
            loadTokens();
        } catch (IOException e) {
            throw new RuntimeException("Не удалось загрузить токены", e);
        }
    }

    private void loadTokens() throws IOException {
        try (InputStream is = new FileInputStream(tokenFile)) {
            properties.load(is);
            vkToken = properties.getProperty("vk.token", "");
            tgToken = properties.getProperty("tg.token", "");
            okToken = properties.getProperty("ok.token", "");
            googleToken = properties.getProperty("google.token", "");
        }
    }

    public void saveTokens() {
        try (OutputStream os = new FileOutputStream(tokenFile)) {
            properties.setProperty("vk.token", vkToken);
            properties.setProperty("tg.token", tgToken);
            properties.setProperty("ok.token", okToken);
            properties.setProperty("google.token", googleToken);
            properties.store(os, "Updated tokens");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Геттеры и сеттеры
    public String getVkToken() { return vkToken; }
    public void setVkToken(String vkToken) { this.vkToken = vkToken; }

    public String getTgToken() { return tgToken; }
    public void setTgToken(String tgToken) { this.tgToken = tgToken; }

    public String getOkToken() { return okToken; }
    public void setOkToken(String okToken) { this.okToken = okToken; }

    public String getGoogleToken() { return googleToken; }
    public void setGoogleToken(String googleToken) { this.googleToken = googleToken; }
}
