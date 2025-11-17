package ru.Sevanalite.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.stereotype.Service;
import ru.Sevanalite.entity.RequestPost;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class GoogleSheetsService {


    private Sheets sheetsService;
    private static final String APPLICATION_NAME = "Google Sheets Example";
    private static final List<String> SCOPES = Arrays.asList(SheetsScopes.SPREADSHEETS);
    private static final String SPREADSHEET_ID = "1mxZ9zWjKTXYjRD0etOUsW6xPSYT0byvv6IiDiXEgKyA";
    private static final String LIST_ID = "Октябрь 2025";

    public GoogleSheetsService() throws IOException, GeneralSecurityException {
        this.sheetsService = getSheetsService();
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
                            if (number >= startNum && number <= endNum) {rowNumbers.add(String.valueOf(i + 1));}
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
        for (RequestPost post : requestPosts) {
            int postNumber = Integer.parseInt(post.getID())+1;  // ID поста соответствует номеру в таблице

            if (postNumber >= startNumber+1 && postNumber <= endNumber+1) {
                // Обновляем данные в колонках K-L
                List<Object> updatedRow = new ArrayList<>();
//                updatedRow.add(post.getMembersCount());  // J - Количество подписчиков
                updatedRow.add(post.getViews());         // K - Просмотры
                updatedRow.add(post.getSumInteractions()); // L - Взаимодействия

                String rangeK_L = LIST_ID+ "!K" + (postNumber) + ":L" + (postNumber);
                ValueRange bodyK_L = new ValueRange().setValues(List.of(updatedRow));

                sheetsService.spreadsheets().values()
                        .update(SPREADSHEET_ID, rangeK_L, bodyK_L)
                        .setValueInputOption("RAW")
                        .execute();

                // Обновляем данные в колонке P
                List<Object> charCountRow = new ArrayList<>();
                charCountRow.add(post.getCharCount());  // P - CharCount

                String rangeP = LIST_ID + "!P" + (postNumber);
                ValueRange bodyP = new ValueRange().setValues(List.of(charCountRow));

                sheetsService.spreadsheets().values()
                        .update(SPREADSHEET_ID, rangeP, bodyP)
                        .setValueInputOption("RAW")
                        .execute();
            }
        }
    }



    public List<String> getPostLinks(int start, int end) throws IOException, GeneralSecurityException {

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
            return new ArrayList<>();
        }

        System.out.println("Поиск чисел от " + start + " до " + end + " в столбце B...");

        // Находим номера строк с числами в диапазоне
        for (int i = 0; i < valuesB.size(); i++) {
            List<Object> row = valuesB.get(i);
            if (row != null && !row.isEmpty() && row.get(0) != null) {
                try {
                    String cellValue = row.get(0).toString().trim();
                    int number = Integer.parseInt(cellValue);

                    if (number >= start && number <= end) {
                        rowNumbers.add(String.valueOf(i + 1));
                        System.out.println("Найдено подходящее число: " + cellValue + " в строке " + (i + 1));
                    }
                } catch (NumberFormatException e) {
                    continue;
                }
            }
        }

        System.out.println("Найдено " + rowNumbers.size() + " строк с числами в диапазоне");

        // Если не нашли подходящих строк, возвращаем пустой список
        if (rowNumbers.isEmpty()) {
            return new ArrayList<>();
        }

        // Теперь получаем данные из столбца H для найденных строк
        List<String> result = new ArrayList<>();

        for (String rowNumber : rowNumbers) {
            String rangeH = "'" + LIST_ID + "'!G" + rowNumber + ":G" + rowNumber;

            ValueRange responseH = getSheetsService()
                    .spreadsheets()
                    .values()
                    .get(SPREADSHEET_ID, rangeH)
                    .execute();

            List<List<Object>> valuesH = responseH.getValues();

            if (valuesH != null && !valuesH.isEmpty() && !valuesH.get(0).isEmpty()) {
                String cellValueH = valuesH.get(0).get(0).toString().trim();
                result.add(cellValueH);
                System.out.println("Строка " + rowNumber + ": значение из столбца G = '" + cellValueH + "'");
            } else {
                System.out.println("Строка " + rowNumber + ": нет данных в столбце G");
            }
        }

        System.out.println("Получено " + result.size() + " значений из столбца G");
        return result;
    }

}
