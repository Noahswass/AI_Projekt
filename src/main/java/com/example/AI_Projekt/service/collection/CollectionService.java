package com.example.AI_Projekt.service.collection;

import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.repository.AppUserRepo;
import com.example.AI_Projekt.repository.CollectionItemRepo;
import com.example.AI_Projekt.service.account.RebrickableLinkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CollectionService {
    private final AppUserRepo appUserRepo;
    private final CollectionItemRepo collectionRepo;
    private final RebrickableLinkService rebrickableLinkService;

    private Integer userId(String appUsername) {
        return appUserRepo.findByUsernameIgnoreCase(appUsername)
                .orElseThrow(() -> new RuntimeException("User not found"))
                .getId();
    }
    public boolean isLinked(String appUsername) {
        return rebrickableLinkService.isLinked(appUsername);
    }
    public List<CollectionItem> listFor(String appUsername, String itemType, Integer themeId) {
        if (themeId != null) {
            return collectionRepo.findByUserIdAndThemeId(userId(appUsername), themeId);
        }
        if (itemType == null || itemType.isBlank()) {
            return collectionRepo.findByUserId(userId(appUsername));
        }
        return collectionRepo.findByUserIdAndItemType(userId(appUsername), itemType);
    }
}
