package ru.Sevanalite.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ru.Sevanalite.entity.RequestPost;
import ru.Sevanalite.repository.RequestService;

import java.util.ArrayList;
import java.util.List;


@Service
public class RequestPostImp implements RequestService {

    private final ServiceVK serviceVK;

    @Autowired
    public RequestPostImp(ServiceVK serviceVK) {
        this.serviceVK = serviceVK;
    }

    //Метод обработки ссылок, получаем лист ссылок, начальный и конечный номера из таблицы
    public List<RequestPost> processLinks(List<String> links, int start, int end) throws Exception {

        List<RequestPost> result = new ArrayList<>();//Создаем пустой лист сущности RequestPost

        System.out.println("Начало обработки ссылок: start=" + start + ", end=" + end + ", всего ссылок=" + links.size());//Создаем пустой лист сущности RequestPost

        for (String link : links) {                     //Цикл обработки листа строк
            System.out.println("Обрабатывается ссылка " + (start) + ": " + link);  // Информация
            String site = determineSite(link);            // Распознавание ссылки
            RequestPost post = null;                      // Создание текущей сущности

            switch (site) { // В зависимости от сайта вызываем соответствующий метод обработки (в будущем добавить ТГ и ОК)
                case "VK":
                    post = serviceVK.processVK(link); // Главный метод получение информацию и запись в сущность
                    post.setID(String.valueOf(start)); // Присваиваем ID для дальнейшей обработки и записи в таблицу
                    start++;// ID = номер строки
                    System.out.println("Успешно обработана VK ссылка: " + link);

                    Thread.sleep(1200);// Задержка для ВК API (ограничение до 3 запросов в секунду, оптимизировать сервис ВК с 3 до 1 запроса на ссылку)
                    break;
                default:
                    System.out.println("Неизвестный сайт: " + link + " Номер: " + (start));
                    start++;
                    break;
            }
            //Сохранение информации в лист
            if (post != null) {
                result.add(post);
                System.out.println("Добавлен пост в результат: ID=" + post.getID());
            }
        }
        //Завершение обработки
        System.out.println("Обработка завершена. Найдено постов: " + result.size());
        return result;
    }

    //Распознаем тип ссылки ВК ТГ ОК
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
