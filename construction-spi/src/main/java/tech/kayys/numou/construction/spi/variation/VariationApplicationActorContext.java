package tech.kayys.numou.construction.spi.variation;

import java.util.UUID;

/** Supplies the authenticated actor from server-side security context; never from command data. */
@FunctionalInterface
public interface VariationApplicationActorContext {
    UUID requireActorId();
}
