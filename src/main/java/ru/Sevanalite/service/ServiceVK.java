package ru.Sevanalite.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import ru.Sevanalite.entity.RequestPost;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;


@Service
public class ServiceVK {

    private String serviceToken;

    // Чтение сервис токена ВК API из файла tokens.properties
    public ServiceVK() {
        String configFilePath = "tokens.properties";
        Properties properties = new Properties();

        try (FileInputStream inputStream = new FileInputStream(configFilePath)) {
            properties.load(inputStream);

            // Получение токена
            this.serviceToken = properties.getProperty("vk.token");

            if (this.serviceToken == null) { // обработка ошибки если не найдем токен
                System.err.println("Токен VK не найден в файле.");
            }

        } catch (IOException e) { //Обработка прочих ошибок
            e.printStackTrace();
            System.err.println("Ошибка при чтении файла с токенами.");
        }
    }

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    public RequestPost processVK(String link) throws Exception {
        validateLink(link); // Проверка ссылки на корректность
        String[] parts = link.substring(link.indexOf("wall") + 4).split("_");

        String ownerId = parts[0]; //ID владельца стены
        String postId = parts[1]; //ID поста

        //Формирование запроса к ВК API
        String apiUrl = String.format(
                "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                ownerId, postId, serviceToken);

        //Отправка запроса и получение ответа
        String response = restTemplate.getForObject(apiUrl, String.class);
        // Преобразование ответа в JSON
        JsonNode root = mapper.readTree(response);
        // Извлечение поля "response" из JSON
        JsonNode posts = root.path("response");

        validatePostResponse(root, posts);//Первичная проверка полученного запроса

        RequestPost requestPost = new RequestPost();//Создание текущего объекта поста

        requestPost.setLink(link); // Присвоение ссылки

        requestPost.setSumInteractions(getSumPostInteractions(ownerId, postId)); //Получение суммы лайков, репостов, комментов

        requestPost.setViews(getPostViews(ownerId, postId));// Получение просмотров

        return requestPost;
    }

    //Получение суммы лайков, репостов, комментов
    public Integer getSumPostInteractions(String ownerId, String postId) {

        try {
            //Запрос
            String apiUrl = String.format(
                    "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                    ownerId, postId, serviceToken
            );

            //Отправка запроса
            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);
            JsonNode post = root.path("response").get(0);

            //Тянем информацию по пути JSONа
            int likes = post.path("likes").path("count").asInt(0);
            int reposts = post.path("reposts").path("count").asInt(0);
            int comments = post.path("comments").path("count").asInt(0);

            int sum = likes + reposts + comments;
            return sum;

        } catch (Exception e) { //Обработка ошибок
            System.err.println("Ошибка при получении суммы лайков, репостов, комментов: " + e.getMessage());
            return null;
        }

    }

    //получение просмотров ВК
    public Integer getPostViews(String ownerId, String postId) {
        try {
            //Формирование запроса
            String apiUrl = String.format(
                    "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                    ownerId, postId, serviceToken
            );
            //Отправка запроса
            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);
            JsonNode post = root.path("response").get(0);

            //Тянем информацию по пути JSONа
            Integer views = post.path("views").path("count").asInt(0);
            if (views < 1000) { //Округление до сотен
                return views;
            } else return ((views + 50) / 100) * 100;

        } catch (Exception e) {
            System.err.println("Ошибка при получении просмотров: " + e.getMessage());
            return null;
        }
    }

    //Метод проверки корректности ссылки ВК (должна содержать только ссылку на пост со стены сообщества)
    private void validateLink(String link) {
        if (link == null || !link.contains("wall")) { // проверки на правильность составления ссылки
            throw new IllegalArgumentException("Ссылка должна содержать 'wall'.");
        }
        String[] parts = link.substring(link.indexOf("wall") + 4).split("_"); // проверки на правильность составления ссылки
        if (parts.length != 2) {
            throw new IllegalArgumentException("Неверный формат ссылки. Пример: https://vk.com/wall-123456_7890");
        }
    }

    //Обработка ошибок содержания поста
    private void validatePostResponse(JsonNode root, JsonNode posts) {
        if (root.has("error")) {
            throw new RuntimeException(root.path("error").path("error_msg").asText("Ошибка VK API"));
        }
        if (!posts.isArray() || posts.size() == 0) {
            throw new RuntimeException("Пост не найден или текст отсутствует.");
        }
    }

}
