package tech.kayys.numou.construction.spi.variation;

/** Supplies the canonical tenant selected by authenticated server-side security context. */
@FunctionalInterface
public interface VariationApplicationTenantContext {
    String requireTenantId();
}
