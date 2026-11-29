package com.example.AI_Projekt.service.collection;


import com.example.AI_Projekt.entity.CollectionItem;

public record CollectionRow(CollectionItem item, String name, String imgUrl,
                            String colourName, String colourRgb) {
}
