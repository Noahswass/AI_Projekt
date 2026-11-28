package com.example.AI_Projekt.repository;

import com.example.AI_Projekt.entity.CollectionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CollectionItemRepo extends JpaRepository<CollectionItem, Integer> {

    List<CollectionItem> findByUserId(Integer userId);
    List<CollectionItem> findByUserIdAndItemType(Integer userId, String itemType);
    @Query("""
        SELECT c FROM CollectionItem c
            join LegoSet s on s.legoSetNum = c.itemRef
        where c.userId = :userId
          and c.itemType = 'SET'
          and s.themeId = :themeId
    """)
    List<CollectionItem> findByUserIdAndThemeId(@Param("userId") Integer userId, @Param("themeId") Integer themeId);

    boolean existsByUserIdAndItemType(Integer userId, String itemType);
    boolean existsByUserId(Integer userId);

}