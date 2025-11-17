package ru.Sevanalite.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RequestPost {

    private String ID;

    private String source = "ВК";

    private String link;

    private int charCount;

    private String text;

    private String groupLink;

    private String groupName;

    private Integer membersCount;

    private String currentPostDate;

    private String contragent;

    private int views;

    private String mainTheme;

    private boolean beglov = false;

    private int likes;

    private int reposts;

    private int comments;

    private int sumInteractions = likes + reposts + comments;



}

