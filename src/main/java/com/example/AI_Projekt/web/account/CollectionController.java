package com.example.AI_Projekt.web.account;

import com.example.AI_Projekt.service.catalog.CatalogService;
import com.example.AI_Projekt.service.collection.CollectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class CollectionController {
    private final CollectionService collectionService;
    private final CatalogService catalogService;

   @GetMapping("/account/collection")
    public String getAccountCollectionPage(Authentication authentication, Model model, @RequestParam(required = false) String type, @RequestParam(required = false) String theme) {
       model.addAttribute("linked", collectionService.isLinked(authentication.getName()));
       Integer themeId = toInteger(theme);
       if (collectionService.isLinked(authentication.getName())) {
           model.addAttribute("items",collectionService.listFor(authentication.getName(), type, themeId));
           model.addAttribute("type",type);
           model.addAttribute("themeId", themeId);
           model.addAttribute("themes", catalogService.themeOptions());
       }
       return "account/collection";
    }
    private Integer toInteger(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }



}
