package com.kbank.service;

import com.kbank.model.KycStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KycServiceMappingTest {

    @Test
    void mapsApprovedDeclinedInReview() {
        assertThat(KycStatus.fromDiditStatus("Approved")).isEqualTo(KycStatus.APPROVED);
        assertThat(KycStatus.fromDiditStatus("Declined")).isEqualTo(KycStatus.DECLINED);
        assertThat(KycStatus.fromDiditStatus("In Review")).isEqualTo(KycStatus.IN_REVIEW);
    }

    @Test
    void mapsIncompleteAndPendingToSafeDefaults() {
        assertThat(KycService.mapDiditStatus(null, KycStatus.NOT_STARTED)).isEqualTo(KycStatus.NOT_STARTED);
        assertThat(KycService.mapDiditStatus("Incomplete", KycStatus.IN_PROGRESS)).isEqualTo(KycStatus.IN_PROGRESS);
        assertThat(KycService.mapDiditStatus("Pending", KycStatus.IN_PROGRESS)).isEqualTo(KycStatus.IN_PROGRESS);
    }

    @Test
    void mapsUnknownToFallbackSafely() {
        assertThat(KycService.mapDiditStatus("SomethingNew", KycStatus.IN_PROGRESS)).isEqualTo(KycStatus.IN_PROGRESS);
    }

    @Test
    void buildsStableVendorData() {
        assertThat(KycService.buildVendorData(42L)).isEqualTo("kbank:cust:42");
    }
}
