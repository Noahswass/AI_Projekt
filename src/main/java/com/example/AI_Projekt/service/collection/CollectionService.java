package com.example.AI_Projekt.service.collection;

import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.entity.LegoColour;
import com.example.AI_Projekt.entity.LegoSet;
import com.example.AI_Projekt.entity.Part;
import com.example.AI_Projekt.repository.*;
import com.example.AI_Projekt.service.account.RebrickableLinkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CollectionService {
    private final AppUserRepo appUserRepo;
    private final CollectionItemRepo collectionItemRepo;
    private final RebrickableLinkService rebrickableLinkService;
    private final LegoSetRepo legoSetRepo;
    private final PartRepo partRepo;
    private final LegoColourRepo legoColourRepo;

    private static final String SET = "SET";

    public List<CollectionRow> rowsFor(String appUsername, String itemType, Integer themeId) {
        List<CollectionItem> items = listFor(appUsername, itemType, themeId);

        // 1. Which numbers do we need to look up?
        Set<String> setNums = new HashSet<>();
        Set<String> partNums = new HashSet<>();
        Set<Integer> colourIds = new HashSet<>();
        for (CollectionItem item : items) {
            if (SET.equals(item.getItemType())) {
                setNums.add(item.getItemRef());
            } else {
                partNums.add(item.getItemRef());
                colourIds.add(item.getColorId());
            }
        }

        // 2. One query per table, kept in a map by number
        Map<String, LegoSet> sets = new HashMap<>();
        for (LegoSet s : legoSetRepo.findByLegoSetNumIn(setNums)) {
            sets.put(s.getLegoSetNum(), s);
        }
        Map<String, Part> parts = new HashMap<>();
        for (Part p : partRepo.findByPartNumIn(partNums)) {
            parts.put(p.getPartNum(), p);
        }
        Map<Integer, LegoColour> colours = new HashMap<>();
        for (LegoColour c : legoColourRepo.findAllById(colourIds)) {
            colours.put(c.getId(), c);
        }

        // 3. One row per item; fall back to the number when the catalog doesn't know it
        List<CollectionRow> rows = new ArrayList<>();
        for (CollectionItem item : items) {
            String name = item.getItemRef();
            String img = null;
            if (SET.equals(item.getItemType())) {
                LegoSet set = sets.get(item.getItemRef());
                if (set != null) {
                    name = set.getName();
                    img = set.getLegoSetImgUrl();
                }
            } else {
                Part part = parts.get(item.getItemRef());
                if (part != null) {
                    name = part.getName();
                    img = part.getPartImgUrl();
                }
            }
            LegoColour colour = colours.get(item.getColorId());
            rows.add(new CollectionRow(item, name, img,
                    colour == null ? null : colour.getName(),
                    colour == null ? null : colour.getRgb()));
        }
        return rows;
    }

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
