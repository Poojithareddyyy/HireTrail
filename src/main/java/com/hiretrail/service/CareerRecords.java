package com.hiretrail.service;

import com.hiretrail.dto.*;
import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.repository.*;
import com.hiretrail.util.Text;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CareerRecords {
    private final ReferralRepository referrals;
    private final OfferRepository offers;
    private final AccountRepository accounts;
    private final Applications applications;

    public CareerRecords(ReferralRepository referrals, OfferRepository offers, AccountRepository accounts,
                         Applications applications) {
        this.referrals = referrals;
        this.offers = offers;
        this.accounts = accounts;
        this.applications = applications;
    }

    public List<Views.ReferralRow> referrals(long userId) {
        return referrals.findByUserIdOrderByContactDateDescIdDesc(userId).stream().map(Mapping::referral).toList();
    }

    @Transactional
    public Views.ReferralRow saveReferral(long userId, Long id, Inputs.ReferralForm form) {
        Referral r = id == null ? new Referral() : referral(userId, id);
        if (id == null) r.user = accounts.findById(userId).orElseThrow(Problem::missing);
        r.company = form.company().strip();
        r.contactName = form.contactName().strip();
        r.contactDetails = Text.clean(form.contactDetails());
        r.contactDate = form.contactDate();
        r.followUpDate = form.followUpDate();
        r.notes = Text.clean(form.notes());
        return Mapping.referral(referrals.save(r));
    }

    @Transactional
    public void deleteReferral(long userId, long id) { referrals.delete(referral(userId, id)); }

    private Referral referral(long userId, long id) {
        return referrals.findByIdAndUserId(id, userId).orElseThrow(Problem::missing);
    }

    public List<Views.OfferRow> offers(long userId, Long appId) {
        if (appId == null) return offers.findByApplicationUserIdOrderByIdDesc(userId).stream().map(Mapping::offer).toList();
        applications.get(userId, appId);
        return offers.findByApplicationIdAndApplicationUserIdOrderByIdDesc(appId, userId).stream().map(Mapping::offer).toList();
    }

    @Transactional
    public Views.OfferRow createOffer(long userId, long appId, Inputs.OfferForm form) {
        Offer o = new Offer();
        o.application = applications.lock(userId, appId);
        apply(o, form);
        return Mapping.offer(offers.save(o));
    }

    @Transactional
    public Views.OfferRow updateOffer(long userId, long id, Inputs.OfferForm form) {
        Offer o = offer(userId, id);
        applications.lock(userId, o.application.getId());
        apply(o, form);
        return Mapping.offer(o);
    }

    @Transactional
    public void deleteOffer(long userId, long id) {
        Offer o = offer(userId, id);
        applications.lock(userId, o.application.getId());
        offers.delete(o);
    }

    private Offer offer(long userId, long id) {
        return offers.findByIdAndApplicationUserId(id, userId).orElseThrow(Problem::missing);
    }

    private void apply(Offer o, Inputs.OfferForm form) {
        String currency = form.currency().toUpperCase(Locale.ROOT);
        try { Currency.getInstance(currency); }
        catch (IllegalArgumentException ex) { throw Problem.field("currency", "Enter a valid ISO currency code."); }
        o.salaryAnnual = form.salaryAnnual();
        o.currency = currency;
        o.location = Text.clean(form.location());
        o.employmentType = Text.clean(form.employmentType());
        o.joiningDate = form.joiningDate();
        o.notes = Text.clean(form.notes());
    }
}
