package org.Cry_Legende.sHCollectibles;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Le serveur s'arrête entre l'écriture d'une trouvaille et sa récompense : elle est rendue, jamais gardée sans rien donner. */
class APayerTest {

    @Test
    void onlyWhatWasNotRewardedIsGivenBack() {
        APayer unpaid = new APayer();
        List<String> given = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        unpaid.add("steve/Cookies/1", () -> given.add("steve/Cookies/1"));
        unpaid.add("alex/Cookies/4", () -> given.add("alex/Cookies/4"));
        unpaid.done("steve/Cookies/1");
        unpaid.giveBack((key, e) -> failed.add(key));
        unpaid.giveBack((key, e) -> failed.add(key));
        assertEquals(List.of("alex/Cookies/4"), given);
        assertEquals(List.of(), failed);
    }

    @Test
    void oneFailureDoesNotStopTheOthers() {
        APayer unpaid = new APayer();
        List<String> given = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        unpaid.add("a", () -> {
            throw new IllegalStateException("base coupée");
        });
        unpaid.add("b", () -> given.add("b"));
        unpaid.giveBack((key, e) -> failed.add(key + " " + e.getMessage()));
        assertEquals(List.of("b"), given);
        assertEquals(List.of("a base coupée"), failed);
    }
}
