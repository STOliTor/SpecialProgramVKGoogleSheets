package ru.Sevanalite.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.api.services.sheets.v4.model.BatchGetValuesResponse;
import com.google.api.services.sheets.v4.model.BatchUpdateValuesRequest;
import com.google.api.services.sheets.v4.model.BatchUpdateValuesResponse;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.stereotype.Service;
import ru.Sevanalite.entity.RequestPost;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

@Service
public class GoogleSheetsService {


    private static final String CONFIG_FILE_PATH = "tokens.properties"; // Путь к файлу с конфигурацией
    private static final String APPLICATION_NAME = "Google Sheets Example";
    private static final List<String> SCOPES = Arrays.asList(SheetsScopes.SPREADSHEETS);
    private String SPREADSHEET_ID;
    private String LIST_ID;
    private Sheets sheetsService;

    // Конструктор для чтения конфигурации из файла
    public GoogleSheetsService() throws IOException, GeneralSecurityException {
        loadConfig();  // Загружаем конфигурацию
        this.sheetsService = getSheetsService();
    }

    private void loadConfig() throws IOException {
        Properties properties = new Properties();

        // Загружаем конфигурацию из файла
        try (FileInputStream inputStream = new FileInputStream(CONFIG_FILE_PATH)) {
            properties.load(inputStream);

            // Извлекаем параметры из файла
            this.SPREADSHEET_ID = properties.getProperty("spreadsheet.id");
            this.LIST_ID = properties.getProperty("sheet.id");

            // Если параметры не найдены, выводим ошибку
            if (SPREADSHEET_ID == null || LIST_ID == null) {
                System.err.println("Не удалось найти необходимые параметры в файле конфигурации.");
            }

        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Ошибка при чтении файла с конфигурацией.");
            throw e;  // Пробрасываем ошибку дальше
        }
    }


    public boolean checkNumbers(String start, String end) {
        try {
            int startNum = Integer.parseInt(start);
            int endNum = Integer.parseInt(end);

            List<Integer> base = new ArrayList<>();
            for (int i = startNum+1; i <= endNum+1; i++) {
                base.add(i);
            }
            String rangeB = "'" + LIST_ID + "'!B:B";
            ValueRange responseB = getSheetsService()
                    .spreadsheets()
                    .values()
                    .get(SPREADSHEET_ID, rangeB)
                    .execute();

            List<String> rowNumbers = new ArrayList<>();
            List<List<Object>> valuesB = responseB.getValues();

            if (valuesB == null || valuesB.isEmpty()) {
                System.out.println("Нет данных в столбце B листа '" + LIST_ID + "'");
                return false;
            }
            for (int i = 0; i < valuesB.size(); i++) {
                List<Object> row = valuesB.get(i);
                if (row != null && !row.isEmpty() && row.get(0) != null) {
                    try {
                        String cellValue = row.get(0).toString().trim();
                        int number = Integer.parseInt(cellValue);
                        if (base.contains(number)){
                            if (number >= startNum+1 && number <= endNum+1) {
                                rowNumbers.add(String.valueOf(i + 1));
                            }
                            else {continue;}
                        }
                    } catch (NumberFormatException e) { continue;}
                }
            }
            if (rowNumbers.isEmpty()) { return false;}
            return true;
        }
        catch (Exception e) {return false;}
    }


    private Sheets getSheetsService() throws IOException, GeneralSecurityException {
        InputStream credentialsStream = getClass().getClassLoader()
                .getResourceAsStream("key.json");

        if (credentialsStream == null) {
            throw new IOException("Файл key.json не найден в resources!");
        }

        GoogleCredentials credentials = GoogleCredentials
                .fromStream(credentialsStream)
                .createScoped(SCOPES);

        return new Sheets.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials))
                .setApplicationName(APPLICATION_NAME)
                .build();
    }

    public void updateDataInSheet(List<RequestPost> requestPosts, int startNumber, int endNumber) throws IOException {

        List<ValueRange> updates = new ArrayList<>();

        for (RequestPost post : requestPosts) {
            int postNumber = Integer.parseInt(post.getID()) + 1;  // ID=номер строки + offset 1

            if (postNumber >= startNumber + 1 && postNumber <= endNumber + 1) {

                // Данные для K–L
                List<Object> updatedRow = List.of(
                        post.getViews(),           // K
                        post.getSumInteractions()  // L
                );

                String rangeK_L = LIST_ID + "!K" + postNumber + ":L" + postNumber;

                updates.add(
                        new ValueRange()
                                .setRange(rangeK_L)
                                .setValues(List.of(updatedRow))
                );

                // Если нужно обновлять P — просто раскомментируй ↓
//            updates.add(
//                    new ValueRange()
//                            .setRange(LIST_ID + "!P" + postNumber)
//                            .setValues(List.of(List.of(post.getCharCount())))
//            );
            }
        }

        if (updates.isEmpty()) {
            System.out.println("Нет данных для обновления.");
            return;
        }

        // Выполняем один batchUpdate
        BatchUpdateValuesRequest batchUpdateRequest = new BatchUpdateValuesRequest()
                .setValueInputOption("RAW")
                .setData(updates);

        BatchUpdateValuesResponse response = sheetsService.spreadsheets()
                .values()
                .batchUpdate(SPREADSHEET_ID, batchUpdateRequest)
                .execute();

        System.out.println("Обновлено диапазонов: " + response.getTotalUpdatedRows());
    }



    public List<String> getPostLinks(int start, int end) throws IOException, GeneralSecurityException {

        String rangeB = "'" + LIST_ID + "'!B:B";

        // 1. Считываем весь столбец B
        ValueRange responseB = getSheetsService()
                .spreadsheets()
                .values()
                .get(SPREADSHEET_ID, rangeB)
                .execute();

        List<List<Object>> valuesB = responseB.getValues();

        if (valuesB == null || valuesB.isEmpty()) {
            System.out.println("Нет данных в столбце B листа '" + LIST_ID + "'");
            return new ArrayList<>();
        }

        System.out.println("Поиск чисел от " + start + " до " + end + " в столбце B...");

        List<String> rowNumbers = new ArrayList<>();

        // 2. Находим строки, подходящие по диапазону
        for (int i = 0; i < valuesB.size(); i++) {
            if (valuesB.get(i) != null && !valuesB.get(i).isEmpty()) {
                try {
                    int number = Integer.parseInt(valuesB.get(i).get(0).toString().trim());
                    if (number >= start && number <= end) {
                        rowNumbers.add(String.valueOf(i + 1));
                        System.out.println("Найдено подходящее число в строке " + (i + 1));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        if (rowNumbers.isEmpty()) {
            return new ArrayList<>();
        }

        System.out.println("Найдено " + rowNumbers.size() + " строк. Загружаем столбец G батч-запросом...");

        // 3. Формируем список всех диапазонов Gx:Gx
        List<String> ranges = new ArrayList<>();
        for (String row : rowNumbers) {
            ranges.add("'" + LIST_ID + "'!G" + row);
        }

        // 4. Выполняем один batchGet запрос
        BatchGetValuesResponse batchResponse = getSheetsService()
                .spreadsheets()
                .values()
                .batchGet(SPREADSHEET_ID)
                .setRanges(ranges)
                .execute();

        List<String> result = new ArrayList<>();

        // 5. Разбираем ответы по порядку
        List<ValueRange> valueRanges = batchResponse.getValueRanges();
        for (int i = 0; i < valueRanges.size(); i++) {
            ValueRange vr = valueRanges.get(i);
            List<List<Object>> vals = vr.getValues();

            if (vals != null && !vals.isEmpty() && !vals.get(0).isEmpty()) {
                String value = vals.get(0).get(0).toString().trim();
                result.add(value);
                System.out.println("Строка " + rowNumbers.get(i)
                        + ": значение из столбца G = '" + value + "'");
            } else {
                System.out.println("Строка " + rowNumbers.get(i)
                        + ": нет данных в столбце G");
            }
        }

        System.out.println("Получено " + result.size() + " значений из столбца G");

        return result;
    }

}
