package com.hiretrail.controller.rest;

import com.hiretrail.dto.*;
import com.hiretrail.security.Identity;
import com.hiretrail.service.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CareerApi {
    private final CareerRecords records;
    private final CsvApplications csv;

    public CareerApi(CareerRecords records, CsvApplications csv) {
        this.records = records;
        this.csv = csv;
    }

    @GetMapping("/referrals")
    List<Views.ReferralRow> referrals(Authentication auth) { return records.referrals(Identity.id(auth)); }

    @PostMapping("/referrals") @ResponseStatus(HttpStatus.CREATED)
    Views.ReferralRow createReferral(Authentication auth, @Valid @RequestBody Inputs.ReferralForm form) {
        return records.saveReferral(Identity.id(auth), null, form);
    }

    @PutMapping("/referrals/{id}")
    Views.ReferralRow editReferral(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.ReferralForm form) {
        return records.saveReferral(Identity.id(auth), id, form);
    }

    @DeleteMapping("/referrals/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteReferral(Authentication auth, @PathVariable long id) { records.deleteReferral(Identity.id(auth), id); }

    @GetMapping("/offers")
    List<Views.OfferRow> offers(Authentication auth) { return records.offers(Identity.id(auth), null); }

    @GetMapping("/applications/{id}/offers")
    List<Views.OfferRow> applicationOffers(Authentication auth, @PathVariable long id) {
        return records.offers(Identity.id(auth), id);
    }

    @PostMapping("/applications/{id}/offers") @ResponseStatus(HttpStatus.CREATED)
    Views.OfferRow createOffer(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.OfferForm form) {
        return records.createOffer(Identity.id(auth), id, form);
    }

    @PutMapping("/offers/{id}")
    Views.OfferRow updateOffer(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.OfferForm form) {
        return records.updateOffer(Identity.id(auth), id, form);
    }

    @DeleteMapping("/offers/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteOffer(Authentication auth, @PathVariable long id) { records.deleteOffer(Identity.id(auth), id); }

    @PostMapping("/applications/import/preview")
    Views.CsvPreview preview(Authentication auth, @Valid @RequestBody Inputs.CsvText data) {
        return csv.preview(Identity.id(auth), data.text());
    }

    @PostMapping("/applications/import") @ResponseStatus(HttpStatus.CREATED)
    List<Views.ApplicationRow> importRows(Authentication auth, @Valid @RequestBody Inputs.CsvImport data) {
        return csv.save(Identity.id(auth), data);
    }
}
