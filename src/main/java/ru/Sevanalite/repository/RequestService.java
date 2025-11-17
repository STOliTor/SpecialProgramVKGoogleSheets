package ru.Sevanalite.repository;



public interface RequestService {
    boolean checkNumbers(int start, int end);
    void updateData(int start, int end);
    void showAlert(String title, String message);
    boolean isValidNumbers(String start, String end);
}
