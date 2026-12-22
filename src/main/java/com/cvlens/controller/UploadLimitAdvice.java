package com.cvlens.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import com.cvlens.service.ScoringService;

/**
 * Boyut sınırını aşan yüklemelerde ana sayfayı anlaşılır bir hatayla gösterir.
 *
 * <p>Multipart istek, hangi controller metodunun çalışacağı belirlenmeden önce ayrıştırıldığı için
 * bu hata controller içindeki bir {@code @ExceptionHandler} ile değil, burada yakalanır.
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

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleMaxUploadSize(MaxUploadSizeExceededException e) {
        ModelAndView mav = new ModelAndView(AnalysisController.VIEW, HttpStatus.CONTENT_TOO_LARGE);
        mav.addObject("error", "Dosya çok büyük: PDF en fazla " + maxFileSize.toMegabytes() + "MB olabilir.");
        mav.addObject("history", scoringService.findHistory());
        return mav;
    }
}
