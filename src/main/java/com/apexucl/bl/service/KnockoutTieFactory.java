package com.apexucl.bl.service;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.KnockoutStage;
import com.apexucl.bl.domain.KnockoutTie;

/** Factory (GoF): creates the right kind of knockout tie for a round (UC-11, UC-12). */
public interface KnockoutTieFactory {

    /** Either club may be null for a later bracket round whose clubs are not known yet. */
    KnockoutTie createTie(Club seeded, Club unseeded, KnockoutStage stage);

    /** Restarts the tie numbering of a round before its ties are generated again. */
    default void resetNumbering(KnockoutStage stage) {
        // factories without numbering have nothing to reset
    }
}
