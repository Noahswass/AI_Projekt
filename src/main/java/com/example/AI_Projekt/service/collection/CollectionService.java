package com.example.AI_Projekt.service.collection;

import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.repository.AppUserRepo;
import com.example.AI_Projekt.repository.CollectionItemRepo;
import com.example.AI_Projekt.service.account.RebrickableLinkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CollectionService {
    private final AppUserRepo appUserRepo;
    private final CollectionItemRepo collectionItemRepo;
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
            return collectionItemRepo.findByUserIdAndThemeId(userId(appUsername), themeId);
        }
        if (itemType == null || itemType.isBlank()) {
            return collectionItemRepo.findByUserId(userId(appUsername));
        }
        return collectionItemRepo.findByUserIdAndItemType(userId(appUsername), itemType);
    }
    @Transactional
    public void update(String appUsername, Integer itemId, Integer quantity, String notes) {
        if (quantity == null || quantity < 1) {
            throw new IllegalArgumentException("Quantity needs to be at least 1");
        }
        if (notes != null && notes.length() >200) {
            throw new IllegalArgumentException("Notes cannot be longer than 200 characters");
        }
        Optional<CollectionItem> item = collectionItemRepo.findByIdAndUserId(itemId,userId(appUsername));
        if (item.isPresent()) {
            item.ifPresent(i -> {
                i.setQuantity(quantity);
                i.setNotes(notes);
            });
            collectionItemRepo.save(item.get());
        }
        else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
        }
    }
}
