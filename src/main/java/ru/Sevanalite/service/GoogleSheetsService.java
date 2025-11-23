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

    //Метод получения настроек из tokens.properties (ID Таблицы и ID Листа)
    private void loadConfig() throws IOException {
        Properties properties = new Properties();
        try (FileInputStream inputStream = new FileInputStream(CONFIG_FILE_PATH)) {// Загрузка настроек из файла
            properties.load(inputStream);

            this.SPREADSHEET_ID = properties.getProperty("spreadsheet.id"); // Получение параметров из файла (ID Таблицы)
            this.LIST_ID = properties.getProperty("sheet.id"); // Получение параметров из файла (ID Листа)

            if (SPREADSHEET_ID == null || LIST_ID == null) {// Если параметры не найдены, обработка ошибка
                System.err.println("Не удалось найти необходимые параметры в файле конфигурации.");
            }

        } catch (IOException e) {
            System.err.println("Ошибка при чтении файла с конфигурацией.");
            throw e;
        }
    }


    //Метод проверки номеров из таблицы
    public boolean checkNumbers(String start, String end) {
        try {
            int startNum = Integer.parseInt(start); //Преобразуем введенные числа в инт
            int endNum = Integer.parseInt(end);

            List<Integer> base = new ArrayList<>(); //Создание листа и запись в лист чисел на основе введенных чисел старт - конец с учетом +1
            for (int i = startNum + 1; i <= endNum + 1; i++) {
                base.add(i);
            }
            String rangeB = "'" + LIST_ID + "'!B:B";
            ValueRange responseB = getSheetsService()//Запрос к таблице и получение столбца В (номера ссылок)
                    .spreadsheets()
                    .values()
                    .get(SPREADSHEET_ID, rangeB)
                    .execute();

            List<String> rowNumbers = new ArrayList<>();
            List<List<Object>> valuesB = responseB.getValues(); //Получение значений столбца В(номера ссылок) в соответствующем формате

            if (valuesB == null || valuesB.isEmpty()) { // проверка на заполнение массива листа значений В
                System.out.println("Нет данных в столбце B листа '" + LIST_ID + "'");
                return false;
            }
            for (int i = 0; i < valuesB.size(); i++) {
                List<Object> row = valuesB.get(i);
                if (row != null && !row.isEmpty() && row.get(0) != null) {
                    try {
                        String cellValue = row.get(0).toString().trim();
                        int number = Integer.parseInt(cellValue); //Парсим по отдельности каждый элемент листа значений В
                        if (base.contains(number)) { //Проверяем на совпадение
                            if (number >= startNum + 1 && number <= endNum + 1) {
                                rowNumbers.add(String.valueOf(i + 1));
                            } else {
                                continue;
                            }
                        }
                    } catch (NumberFormatException e) {
                        continue;
                    }
                }
            }
            if (rowNumbers.isEmpty()) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    //Получение ключей для google API из файла для формирования запроса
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

    //Метод обновление данных в колонках K L
    public void updateDataInSheet(List<RequestPost> requestPosts, int startNumber, int endNumber) throws IOException {
        List<ValueRange> updates = new ArrayList<>();
        for (RequestPost post : requestPosts) {
            int postNumber = Integer.parseInt(post.getID()) + 1;  // ID=номер строки + offset 1
            if (postNumber >= startNumber + 1 && postNumber <= endNumber + 1) {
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
            }
        }
        // Выполняем один batchUpdate
        BatchUpdateValuesRequest batchUpdateRequest = new BatchUpdateValuesRequest()
                .setValueInputOption("RAW")
                .setData(updates);

        BatchUpdateValuesResponse response = sheetsService.spreadsheets()
                .values()
                .batchUpdate(SPREADSHEET_ID, batchUpdateRequest)
                .execute();

        System.out.println("Обновлено: " + response.getTotalUpdatedRows());
    }

    //Метод получение листа ссылок
    public List<String> getPostLinks(int start, int end) throws IOException, GeneralSecurityException {

        String rangeB = "'" + LIST_ID + "'!B:B";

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

        //Находим строки, подходящие по диапазону
        for (int i = 0; i < valuesB.size(); i++) {
            if (valuesB.get(i) != null && !valuesB.get(i).isEmpty()) {
                try {
                    int number = Integer.parseInt(valuesB.get(i).get(0).toString().trim());
                    if (number >= start && number <= end) {
                        rowNumbers.add(String.valueOf(i + 1));
                        System.out.println("Найдено подходящее число в строке " + (i + 1));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (rowNumbers.isEmpty()) {
            return new ArrayList<>();
        }

        System.out.println("Найдено " + rowNumbers.size() + " строк. Загружаем столбец G батч-запросом...");

        //Формируем список всех диапазонов Gx:Gx
        List<String> ranges = new ArrayList<>();
        for (String row : rowNumbers) {
            ranges.add("'" + LIST_ID + "'!G" + row);
        }

        //Выполняем один batchGet запрос
        BatchGetValuesResponse batchResponse = getSheetsService()
                .spreadsheets()
                .values()
                .batchGet(SPREADSHEET_ID)
                .setRanges(ranges)
                .execute();

        List<String> result = new ArrayList<>();

        //Разбираем ответы по порядку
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
