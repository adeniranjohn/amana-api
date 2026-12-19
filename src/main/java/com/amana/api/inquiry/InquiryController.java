package com.amana.api.inquiry;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.inquiry.InquiryService.InquiryCreate;
import com.amana.api.inquiry.InquiryService.InquiryView;

import jakarta.validation.Valid;

@RestController
public class InquiryController {

    private final InquiryService inquiries;

    public InquiryController(InquiryService inquiries) {
        this.inquiries = inquiries;
    }

    /** The "Talk to us" form for homes with several staff, shops, estates and small companies. */
    @PostMapping("/api/business-inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public InquiryView create(@Valid @RequestBody InquiryCreate req) {
        return inquiries.create(req);
    }
}
