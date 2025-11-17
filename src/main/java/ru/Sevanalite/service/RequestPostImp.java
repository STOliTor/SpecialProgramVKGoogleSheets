package ru.Sevanalite.service;


import javafx.scene.control.Alert;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


import ru.Sevanalite.entity.RequestPost;
import ru.Sevanalite.repository.RequestService;

import java.util.ArrayList;
import java.util.List;


@Service
public class RequestPostImp  implements RequestService {

    private final GoogleSheetsService googleSheetsService;
    private final ServiceVK serviceVK;
//    private final ServiceTG serviceTG;


    // Constructor Injection for both dependencies
    @Autowired
    public RequestPostImp(GoogleSheetsService googleSheetsService, ServiceVK serviceVK) {
        this.googleSheetsService = googleSheetsService;
        this.serviceVK = serviceVK;
//        this.serviceTG = serviceTG;
    }

    @Override
    public boolean checkNumbers(int start, int end) {
        // Проверяем, что начальный номер меньше конечного и оба положительные
        return start > 0 && end > 0 && start <= end;
    }

    @Override
    public void updateData(int start, int end) {
        // Логика обновления данных таблицы
        // Эта логика должна быть реализована согласно вашему функционалу
        System.out.println("Обновление данных с номерами: от " + start + " до " + end);
    }

    @Override
    public void showAlert(String title, String message) {
        // Отображаем сообщение с помощью стандартного окна
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @Override
    public boolean isValidNumbers(String start, String end) {
        try {
            // Преобразуем строки в числа
            int startNum = Integer.parseInt(start);
            int endNum = Integer.parseInt(end);

            // Проверка на то, что начальный номер меньше конечного
            return startNum > 0 && endNum > 0 && startNum <= endNum;
        } catch (NumberFormatException e) {
            return false; // Если это не числа, то считаем неверными
        }
    }

    public List<RequestPost> processLinks(List<String> links, int start, int end) throws Exception {
        List<RequestPost> result = new ArrayList<>();

        System.out.println("Начало обработки ссылок: start=" + start + ", end=" + end + ", всего ссылок=" + links.size());

        for (int i = 0; i < links.size(); i++) {
            String link = links.get(i);

            // Проверяем, находится ли текущий индекс в нужном диапазоне
            if (i >= 0 && i  <= end) {
                System.out.println("Обрабатывается ссылка " + (i ) + ": " + link);

                String site = determineSite(link);
                RequestPost post = null;

                // В зависимости от сайта вызываем соответствующий метод обработки
                switch (site) {
                    case "VK":
                        post = serviceVK.processVK(link);
                        post.setID(String.valueOf(start));
                        start++;// ID = номер строки (начиная с 1)
                        System.out.println("Успешно обработана VK ссылка: " + link);

                        try {
                            Thread.sleep(3500);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            e.printStackTrace();
                        }
                        break;
//                case "Telegram":
//                      post = serviceTG.getPostData(link);
//                    break;
//                case "OK":
//                    post = processOK(link);
//                    break;
                    default:
                        System.out.println("Неизвестный сайт: " + link + " Номер: " + (i + 1));
                        start++;
                        break;
                }

                if (post != null) {
                    result.add(post);
                    System.out.println("Добавлен пост в результат: ID=" + post.getID());
                }
            }
        }

        System.out.println("Обработка завершена. Найдено постов: " + result.size());
        return result;
    }

    private static String determineSite(String link) {
        if (link.contains("vk.com")) {
            return "VK";
        } else if (link.contains("t.me")) {
            return "Telegram";
        } else if (link.contains("ok.ru")) {
            return "OK";
        } else {
            return "Unknown";
        }
    }

}
