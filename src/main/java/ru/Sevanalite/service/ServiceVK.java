package ru.Sevanalite.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import ru.Sevanalite.entity.RequestPost;

import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;


@Service
public class ServiceVK {

    private String serviceToken;

    // Конструктор для чтения токена из файла
    public ServiceVK() {
        String configFilePath = "tokens.properties";  // Путь к файлу с токенами в корне проекта
        Properties properties = new Properties();

        try (FileInputStream inputStream = new FileInputStream(configFilePath)) {
            // Загружаем свойства из файла
            properties.load(inputStream);

            // Получаем токен для VK
            this.serviceToken = properties.getProperty("vk.token");

            // Если токен не найден, выводим ошибку
            if (this.serviceToken == null) {
                System.err.println("Токен VK не найден в файле.");
            }

        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Ошибка при чтении файла с токенами.");
        }
    }

    public String getVkToken() {
        return serviceToken;
    }

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    public RequestPost processVK(String link) throws Exception {

        validateLink(link);

        String[] parts = link.substring(link.indexOf("wall") + 4).split("_");


        String ownerId = parts[0];
        String postId = parts[1];

        String apiUrl = String.format(
                "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                ownerId, postId, serviceToken);

        String response = restTemplate.getForObject(apiUrl, String.class);
        JsonNode root = mapper.readTree(response);
        JsonNode posts = root.path("response");

        validatePostResponse(root, posts);

        String rawText = posts.get(0).path("text").asText("").trim();

        RequestPost requestPost = new RequestPost();
        String cleanedText = cleanText(rawText);

        requestPost.setLink(link);
        requestPost.setText(cleanedText);

        requestPost.setCharCount(countVisibleChars(cleanedText));

        requestPost.setSource("ВК");

//        String groupLink = extractGroupLink(rawText, ownerId);
//        requestPost.setGroupLink(groupLink);

//        requestPost.setGroupName(getGroupName(groupLink, requestPost.getSource()));

//        requestPost.setMembersCount(getGroupMembersCount(groupLink));

        requestPost.setSumInteractions(getSumPostInteractions(ownerId, postId));

        requestPost.setCurrentPostDate(getPostDate());

        requestPost.setViews(getPostViews(ownerId, postId));

        return requestPost;
    }
    
    private static String determineSource(String link) {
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

    private String cleanText(String text) {
        text = text.replaceAll("https?://\\S+\\|([^\\s\\]]+)", "$1");
        text = text.replaceAll("\\[([^\\]]+)](?:\\([^\\)]+\\))?", "$1");

        String cleaned = text.replaceAll("[\\u200B-\\u200F\\u2028-\\u202F\\uFEFF]", "");
        cleaned = cleaned.codePoints()
                .filter(cp -> !isEmoji(cp))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();

        cleaned = cleaned.replaceAll("\\r\\n|\\r|\\n", "\n");
        cleaned = cleaned.replaceAll("[ \\t]+", " ");
        cleaned = cleaned.replaceAll("(?m)^[ \t]*\n", "\n");

        return cleaned.trim();
    }

    private int countVisibleChars(String text) {
        return (int) text.codePoints()
                .filter(cp -> !Character.isWhitespace(cp))
                .filter(cp -> !isEmoji(cp))
                .count();
    }

    private boolean isEmoji(int cp) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(cp);
        return (cp >= 0x1F600 && cp <= 0x1F64F) ||
                (cp >= 0x1F300 && cp <= 0x1F5FF) ||
                (cp >= 0x1F680 && cp <= 0x1F6FF) ||
                (cp >= 0x2600 && cp <= 0x26FF) ||
                (cp >= 0x2700 && cp <= 0x27BF) ||
                (cp >= 0x1F900 && cp <= 0x1F9FF) ||
                (cp >= 0x1FA70 && cp <= 0x1FAFF) ||
                (cp >= 0x1F1E6 && cp <= 0x1F1FF) ||
                (cp >= 0xFE00 && cp <= 0xFE0F) ||
                block == Character.UnicodeBlock.EMOTICONS ||
                block == Character.UnicodeBlock.MISCELLANEOUS_SYMBOLS_AND_PICTOGRAPHS ||
                block == Character.UnicodeBlock.TRANSPORT_AND_MAP_SYMBOLS ||
                block == Character.UnicodeBlock.SUPPLEMENTAL_SYMBOLS_AND_PICTOGRAPHS ||
                block == Character.UnicodeBlock.SYMBOLS_AND_PICTOGRAPHS_EXTENDED_A ||
                block == Character.UnicodeBlock.DINGBATS ||
                block == Character.UnicodeBlock.MISCELLANEOUS_SYMBOLS ||
                block == Character.UnicodeBlock.MISCELLANEOUS_TECHNICAL ||
                block == Character.UnicodeBlock.ENCLOSED_ALPHANUMERIC_SUPPLEMENT ||
                block == Character.UnicodeBlock.ENCLOSED_IDEOGRAPHIC_SUPPLEMENT;
    }

    private String extractGroupLink(String text, String ownerId) {
        if (ownerId.startsWith("-")) {
            return "https://vk.com/club" + ownerId.substring(1);
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("https?://vk\\.com/([\\w\\-]+)").matcher(text);
        if (matcher.find()) {
            return "https://vk.com/" + matcher.group(1);
        }
        return null;
    }

    private String getGroupName(String groupLink, String sourceValue) {
        try {
            if (groupLink == null) return null;
            String groupIdOrName = groupLink.replace("https://vk.com/", "");
            String apiUrl = String.format(
                    "https://api.vk.com/method/groups.getById?group_id=%s&access_token=%s&v=5.131",
                    groupIdOrName, serviceToken);

            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);
            if (root.has("error")) return null;

            JsonNode groups = root.path("response");
            if (groups.isArray() && groups.size() > 0) {
                String groupName = groups.get(0).path("name").asText(null) + " " + determineSource(sourceValue);
                return groupName;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Integer getGroupMembersCount(String groupLink) {
        try {
            if (groupLink == null) return null;
            String groupIdOrName = groupLink.replace("https://vk.com/", "");
            String apiUrl = String.format(
                    "https://api.vk.com/method/groups.getById?group_id=%s&fields=members_count&access_token=%s&v=5.131",
                    groupIdOrName, serviceToken);

            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);
            if (root.has("error")) return null;

            JsonNode groups = root.path("response");
            if (groups.isArray() && groups.size() > 0) {
                return groups.get(0).path("members_count").asInt(0);
            }
        } catch (Exception ignored) {}
        return null;
    }

    public Integer getSumPostInteractions(String ownerId, String postId) {

        try {
            String apiUrl = String.format(
                    "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                    ownerId, postId, serviceToken
            );

            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);

            if (root.has("error")) {
                return null; // или выбросить исключение
            }

            JsonNode post = root.path("response").get(0);

            int likes = post.path("likes").path("count").asInt(0);
            int reposts = post.path("reposts").path("count").asInt(0);
            int comments = post.path("comments").path("count").asInt(0);

            int sum = likes + reposts + comments;
            return sum;

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }

    }

    public String getPostDate() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        return now.format(formatter);
    }

    private void validateLink(String link) {
        if (link == null || !link.contains("wall")) {
            throw new IllegalArgumentException("Ссылка должна содержать 'wall'.");
        }

        String[] parts = link.substring(link.indexOf("wall") + 4).split("_");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Неверный формат ссылки. Пример: https://vk.com/wall-123456_7890");
        }
    }

    private void validatePostResponse(JsonNode root, JsonNode posts) {
        if (root.has("error")) {
            throw new RuntimeException(root.path("error").path("error_msg").asText("Ошибка VK API"));
        }

        if (!posts.isArray() || posts.size() == 0) {
            throw new RuntimeException("Пост не найден или текст отсутствует.");
        }

        String rawText = posts.get(0).path("text").asText("").trim();
        if (rawText.isEmpty()) {
            throw new RuntimeException("Текст поста пустой.");
        }
    }

    public Integer getPostViews(String ownerId, String postId) {
        try {
            String apiUrl = String.format(
                    "https://api.vk.com/method/wall.getById?posts=%s_%s&access_token=%s&v=5.131",
                    ownerId, postId, serviceToken
            );

            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode root = mapper.readTree(response);

            if (root.has("error")) {
                System.err.println("Ошибка VK API при получении просмотров: " + root.path("error").path("error_msg").asText());
                return null;
            }

            JsonNode post = root.path("response").get(0);

            if (post.has("views")) {
                Integer views = post.path("views").path("count").asInt(0);
                if (views < 1000) {
                    return views;
                }
                else return ((views + 50) / 100) * 100;
//                return post.path("views").path("count").asInt(0);
            } else {
                System.out.println("Поле 'views' не найдено в ответе API");
                return 0;
            }

        } catch (Exception e) {
            System.err.println("Ошибка при получении просмотров: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    public static int roundToHundreds(int value) {
        if (value < 1000) {
            return value;
        }
        return ((value + 50) / 100) * 100;
    }

}
