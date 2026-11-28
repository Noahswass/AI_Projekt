package com.example.AI_Projekt.web.account;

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

   @GetMapping("/account/collection")
    public String getAccountCollectionPage(Authentication authentication, Model model, @RequestParam(required = false) String type) {
       model.addAttribute("linked", collectionService.isLinked(authentication.getName()));
       if (collectionService.isLinked(authentication.getName())) {
           model.addAttribute("items",collectionService.listFor(authentication.getName(),type));
           model.addAttribute("type",type);
       }
       return "account/collection";
    }



}
