//package ru.Sevanalite.service;
//
//import com.github.badoualy.telegram.api.Kotlogram;
//import com.github.badoualy.telegram.api.TelegramApp;
//import com.github.badoualy.telegram.api.TelegramClient;
//import com.github.badoualy.telegram.mtproto.auth.AuthKey;
//
//import com.github.badoualy.telegram.tl.api.*;
//import com.github.badoualy.telegram.tl.api.auth.TLAuthorization;
//import com.github.badoualy.telegram.tl.api.auth.TLSentCode;
//import com.github.badoualy.telegram.tl.api.contacts.TLResolvedPeer;
//import com.github.badoualy.telegram.tl.api.messages.TLAbsMessages;
//import com.github.badoualy.telegram.tl.api.messages.TLMessages;
//import com.github.badoualy.telegram.tl.api.messages.TLMessagesSlice;
//import com.github.badoualy.telegram.tl.api.request.TLRequestAuthSendCode;
//import com.github.badoualy.telegram.tl.api.request.TLRequestAuthSignIn;
//import com.github.badoualy.telegram.tl.api.request.TLRequestChannelsGetMessages;
//import com.github.badoualy.telegram.tl.api.request.TLRequestContactsResolveUsername;
//import com.github.badoualy.telegram.tl.core.TLIntVector;
//import com.github.badoualy.telegram.tl.core.TLMethod;
//import com.github.badoualy.telegram.tl.exception.RpcErrorException;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Service;
//import ru.Sevanalite.config.TelegramConfig;
//import ru.Sevanalite.entity.RequestPost;
//
//import java.io.File;
//import java.io.IOException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.CompletableFuture;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//
//@Slf4j
//@Service
//public class ServiceTG {
//
//    private final TelegramConfig config;
//    private TelegramClient client;
//    private boolean isAuthorized = false;
//
//    // Директория для хранения состояния сессии
//    private static final String SESSION_DIR = "telegram_sessions";
//
//    public ServiceTG(TelegramConfig config) {
//        this.config = config;
//        initializeClient();
//    }
//
//    /**
//     * Инициализация Telegram клиента
//     */
//    private void initializeClient() {
//        try {
//            // Создаем директорию для сессий если не существует
//            File sessionDir = new File(SESSION_DIR);
//            if (!sessionDir.exists()) {
//                sessionDir.mkdirs();
//            }
//
//            // Создаем конфигурацию приложения
//            TelegramApp app = new TelegramApp(config.getApiId(), config.getApiHash(), config.getDeviceModel(),
//                    config.getSystemVersion(), config.getAppVersion(), config.getLangCode());
//
//            // Создаем клиента
//            client = Kotlogram.getDefaultClient(app, config.getPhoneNumber(), sessionDir);
//
//            log.info("Telegram Kotlogram клиент инициализирован");
//
//            // Проверяем авторизацию
//            checkAuthorization();
//
//        } catch (Exception e) {
//            log.error("Ошибка инициализации Telegram клиента: {}", e.getMessage(), e);
//        }
//    }
//
//    /**
//     * Проверка авторизации
//     */
//    private void checkAuthorization() {
//        try {
//            // Простой способ проверить авторизацию - попробовать получить настройки
//            client.updatesGetState();
//            isAuthorized = true;
//            log.info("Клиент авторизован в Telegram");
//        } catch (Exception e) {
//            log.warn("Клиент не авторизован: {}", e.getMessage());
//            isAuthorized = false;
//            startAuthentication();
//        }
//    }
//
//    /**
//     * Запуск процесса авторизации
//     */
//    private void startAuthentication() {
//        try {
//            log.info("Запуск авторизации для номера: {}", config.getPhoneNumber());
//
//            TLRequestAuthSendCode request = new TLRequestAuthSendCode(
//                    config.getPhoneNumber(),
//                    config.getApiId(),
//                    config.getApiHash()
//            );
//
//            TLSentCode sentCode = client.authSendCode(request);
//            log.info("Код подтверждения отправлен. Тип: {}", sentCode.getType().getClass().getSimpleName());
//
//        } catch (Exception e) {
//            log.error("Ошибка при запросе кода авторизации: {}", e.getMessage(), e);
//        }
//    }
//
//    /**
//     * Завершение авторизации с кодом
//     */
//    public void completeAuthentication(String authCode) {
//        try {
//            TLRequestAuthSignIn signInRequest = new TLRequestAuthSignIn(
//                    config.getPhoneNumber(),
//                    config.getApiHash(),
//                    authCode
//            );
//
//            TLAuthorization authorization = client.authSignIn(signInRequest);
//            isAuthorized = true;
//            log.info("Авторизация успешна для пользователя: {}",
//                    authorization.getUser().getFirstName());
//
//        } catch (Exception e) {
//            log.error("Ошибка завершения авторизации: {}", e.getMessage(), e);
//        }
//    }
//
//    /**
//     * Основной метод для получения данных поста из Telegram
//     */
//    public RequestPost getPostData(String postUrl) {
//        RequestPost post = new RequestPost();
//        post.setLink(postUrl);
//        post.setSource("Telegram");
//
//        if (!isAuthorized) {
//            post.setText("Ошибка: Не авторизован в Telegram. Требуется код подтверждения.");
//            post.setCharCount(0);
//            return post;
//        }
//
//        try {
//            ChannelPostInfo channelInfo = parseTelegramUrl(postUrl);
//            if (channelInfo == null) {
//                throw new IllegalArgumentException("Неверный формат Telegram URL: " + postUrl);
//            }
//
//            log.info("Получаем данные поста {} из канала {}",
//                    channelInfo.getPostId(), channelInfo.getChannelUsername());
//
//            // Получаем информацию о канале
//            TLInputPeerChannel channel = resolveChannel(channelInfo.getChannelUsername());
//            if (channel == null) {
//                throw new RuntimeException("Канал не найден: " + channelInfo.getChannelUsername());
//            }
//
//            // Получаем сообщение из канала
//            TLAbsMessage message = getChannelMessage(channel, channelInfo.getPostId());
//            if (message == null) {
//                throw new RuntimeException("Сообщение не найдено: " + channelInfo.getPostId());
//            }
//
//            // Извлекаем текст сообщения
//            String messageText = extractMessageText(message);
//            if (messageText != null && !messageText.trim().isEmpty()) {
//                post.setText(messageText.trim());
//                post.setCharCount(messageText.trim().length());
//
//                // Дополнительная информация
//                extractAdditionalInfo(message, post, channelInfo.getChannelUsername());
//
//                log.info("Успешно получен текст поста. Символов: {}", messageText.trim().length());
//            } else {
//                log.warn("Текст поста пустой или не найден");
//                post.setText("");
//                post.setCharCount(0);
//            }
//
//        } catch (Exception e) {
//            log.error("Ошибка при получении данных поста: {}", e.getMessage(), e);
//            post.setText("Ошибка: " + e.getMessage());
//            post.setCharCount(0);
//        }
//
//        return post;
//    }
//
//    /**
//     * Получает информацию о канале по username
//     */
//    private TLInputPeerChannel resolveChannel(String channelUsername) {
//        try {
//            TLRequestContactsResolveUsername request = new TLRequestContactsResolveUsername(channelUsername);
//            TLResolvedPeer resolvedPeer = client.contactsResolveUsername(request);
//
//            if (resolvedPeer.getPeer() instanceof TLPeerChannel) {
//                TLPeerChannel peerChannel = (TLPeerChannel) resolvedPeer.getPeer();
//                TLChannel channel = findChannelInChats(resolvedPeer.getChats(), peerChannel.getChannelId());
//
//                if (channel != null) {
//                    TLInputPeerChannel inputChannel = new TLInputPeerChannel();
//                    inputChannel.setChannelId(channel.getId());
//                    inputChannel.setAccessHash(channel.getAccessHash());
//                    return inputChannel;
//                }
//            }
//
//        } catch (Exception e) {
//            log.error("Ошибка при получении информации о канале: {}", e.getMessage(), e);
//        }
//        return null;
//    }
//
//    /**
//     * Находит канал в списке чатов
//     */
//    private TLChannel findChannelInChats(List<TLAbsChat> chats, int channelId) {
//        for (TLAbsChat chat : chats) {
//            if (chat instanceof TLChannel) {
//                TLChannel channel = (TLChannel) chat;
//                if (channel.getId() == channelId) {
//                    return channel;
//                }
//            } else if (chat instanceof TLChannelForbidden) {
//                TLChannelForbidden channel = (TLChannelForbidden) chat;
//                if (channel.getId() == channelId) {
//                    // Возвращаем минимальную информацию о запрещенном канале
//                    TLChannel result = new TLChannel();
//                    result.setId(channel.getId());
//                    result.setAccessHash(channel.getAccessHash());
//                    return result;
//                }
//            }
//        }
//        return null;
//    }
//
//    /**
//     * Получает сообщение из канала
//     */
//    private TLAbsMessage getChannelMessage(TLInputPeerChannel channel, int messageId) {
//        try {
//            // Создаем список ID сообщений
//            TLIntVector messageIds = new TLIntVector();
//            messageIds.add(messageId);
//
//            TLRequestChannelsGetMessages request = new TLRequestChannelsGetMessages(
//                    channel, messageIds
//            );
//
//            TLAbsMessages messages = client.channelsGetMessages(request);
//
//            if (messages instanceof TLMessages) {
//                TLMessages messagesList = (TLMessages) messages;
//                if (!messagesList.getMessages().isEmpty()) {
//                    return messagesList.getMessages().get(0);
//                }
//            } else if (messages instanceof TLMessagesSlice) {
//                TLMessagesSlice messagesSlice = (TLMessagesSlice) messages;
//                if (!messagesSlice.getMessages().isEmpty()) {
//                    return messagesSlice.getMessages().get(0);
//                }
//            }
//
//        } catch (Exception e) {
//            log.error("Ошибка при получении сообщения: {}", e.getMessage(), e);
//        }
//        return null;
//    }
//
//    /**
//     * Извлекает текст из сообщения
//     */
//    private String extractMessageText(TLAbsMessage message) {
//        if (message instanceof TLMessage) {
//            TLMessage tlMessage = (TLMessage) message;
//            return tlMessage.getMessage() != null ? tlMessage.getMessage() : "";
//        } else if (message instanceof TLMessageService) {
//            // Сервисные сообщения (вступление в канал и т.д.)
//            return "[Service Message]";
//        } else if (message instanceof TLMessageEmpty) {
//            return "";
//        }
//        return "";
//    }
//
//    /**
//     * Извлекает дополнительную информацию о посте
//     */
//    private void extractAdditionalInfo(TLAbsMessage message, RequestPost post, String channelUsername) {
//        try {
//            if (message instanceof TLMessage) {
//                TLMessage tlMessage = (TLMessage) message;
//
//                // Дата поста
//                post.setCurrentPostDate(String.valueOf(tlMessage.getDate()));
//
//                // Просмотры
//                if (tlMessage.getViews() != null) {
//                    post.setViews(tlMessage.getViews());
//                }
//
//                // Информация о канале
//                post.setGroupLink("https://t.me/" + channelUsername);
//                post.setGroupName(channelUsername);
//
//                // Медиа-информация если есть
//                if (tlMessage.getMedia() != null) {
//                    extractMediaInfo(tlMessage.getMedia(), post);
//                }
//            }
//
//        } catch (Exception e) {
//            log.warn("Не удалось извлечь дополнительную информацию: {}", e.getMessage());
//        }
//    }
//
//    /**
//     * Извлекает информацию о медиа
//     */
//    private void extractMediaInfo(TLAbsMessageMedia media, RequestPost post) {
//        if (media instanceof TLMessageMediaPhoto) {
//            post.setText(post.getText() + " [Фото]");
//        } else if (media instanceof TLMessageMediaDocument) {
//            post.setText(post.getText() + " [Документ]");
//        } else if (media instanceof TLMessageMediaWebPage) {
//            post.setText(post.getText() + " [Веб-страница]");
//        }
//    }
//
//    /**
//     * Парсит URL Telegram поста
//     */
//    private ChannelPostInfo parseTelegramUrl(String postUrl) {
//        Pattern pattern = Pattern.compile("https?://t\\.me/([a-zA-Z0-9_]+)/(\\d+)");
//        Matcher matcher = pattern.matcher(postUrl);
//
//        if (matcher.find()) {
//            String channelUsername = matcher.group(1);
//            int postId = Integer.parseInt(matcher.group(2));
//            return new ChannelPostInfo(channelUsername, postId);
//        }
//
//        return null;
//    }
//
//    /**
//     * Закрытие клиента при завершении
//     */
//    public void close() {
//        if (client != null) {
//            try {
//                client.close();
//                log.info("Telegram клиент закрыт");
//            } catch (IOException e) {
//                log.error("Ошибка при закрытии клиента: {}", e.getMessage());
//            }
//        }
//    }
//
//    public boolean isAuthorized() {
//        return isAuthorized;
//    }
//
//    /**
//     * Вспомогательный класс для хранения информации о посте
//     */
//    private static class ChannelPostInfo {
//        private final String channelUsername;
//        private final int postId;
//
//        public ChannelPostInfo(String channelUsername, int postId) {
//            this.channelUsername = channelUsername;
//            this.postId = postId;
//        }
//
//        public String getChannelUsername() { return channelUsername; }
//        public int getPostId() { return postId; }
//    }
//}