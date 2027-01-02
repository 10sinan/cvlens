package com.cvlens.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import com.cvlens.model.RoleName;
import com.cvlens.service.ScoringService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Boyut sınırını aşan yüklemelerde ana sayfayı anlaşılır bir hatayla gösterir.
 *
 * <p>Multipart istek, hangi controller metodunun çalışacağı belirlenmeden önce ayrıştırıldığı için
 * bu hata controller içindeki bir {@code @ExceptionHandler} ile değil, burada yakalanır.
 *
 * <p>Sınır aşılınca Tomcat isteğin tüm alanlarını atar; formdaki metinler burada geri verilemez. Bu yüzden
 * sayfa boyutu göndermeden önce tarayıcıda denetler, bu sınıf ona sınırı verir ve yedek olarak kalır.
 */
@ControllerAdvice
public class UploadLimitAdvice {

    private final ScoringService scoringService;
    private final DataSize maxFileSize;

    public UploadLimitAdvice(ScoringService scoringService,
                             @Value("${spring.servlet.multipart.max-file-size}") DataSize maxFileSize) {
        this.scoringService = scoringService;
        this.maxFileSize = maxFileSize;
    }

    /** Tarayıcıdaki boyut denetiminin kullandığı sınır ve mesaj. */
    @ModelAttribute
    public void addUploadLimit(Model model) {
        model.addAttribute("maxUploadBytes", maxFileSize.toBytes());
        model.addAttribute("uploadTooLargeMessage", tooLargeMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleMaxUploadSize(MaxUploadSizeExceededException e, HttpServletRequest request) {
        ModelAndView mav = new ModelAndView(AnalysisController.VIEW, HttpStatus.CONTENT_TOO_LARGE);
        mav.addObject("error", tooLargeMessage());
        // Hata sayfası @ModelAttribute metotlarından geçmez.
        mav.addObject("maxUploadBytes", maxFileSize.toBytes());
        mav.addObject("uploadTooLargeMessage", tooLargeMessage());
        mav.addObject("history", scoringService.findHistory(request.getRemoteUser()));
        mav.addObject("currentUser", request.getRemoteUser());
        mav.addObject("isAdmin", request.isUserInRole(RoleName.ADMIN.name()));
        return mav;
    }

    private String tooLargeMessage() {
        return "Dosya çok büyük: PDF en fazla " + maxFileSize.toMegabytes() + "MB olabilir.";
    }
}
