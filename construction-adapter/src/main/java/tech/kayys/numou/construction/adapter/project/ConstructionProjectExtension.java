package tech.kayys.numou.construction.adapter.project;

import tech.kayys.numou.project.spi.extension.ProjectExtension;
import tech.kayys.numou.project.spi.extension.ProjectExtensionDescriptor;
import tech.kayys.numou.project.spi.extension.WorkItemCapability;
import tech.kayys.numou.project.spi.extension.WorkItemTypeDescriptor;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Declares the Construction-owned work-item types that may participate in
 * generic Project workflows. WBS hierarchy and construction state remain
 * authoritative in the Construction bounded context.
 *
 * <p>This is a metadata declaration only. Runtime discovery/registration is
 * performed by the host when its extension registry is available.</p>
 */
public final class ConstructionProjectExtension implements ProjectExtension {

    public static final String EXTENSION_ID = "numou-construction";
    public static final String VERSION = "0.1.0-SNAPSHOT";

    private static final Set<WorkItemCapability> WORK_CAPABILITIES = Set.of(
            WorkItemCapability.HIERARCHY,
            WorkItemCapability.SCHEDULING,
            WorkItemCapability.PROGRESS_TRACKING,
            WorkItemCapability.ASSIGNMENT,
            WorkItemCapability.DEPENDENCIES
    );

    @Override
    public ProjectExtensionDescriptor descriptor() {
        return new ProjectExtensionDescriptor(
                EXTENSION_ID,
                "Numou Construction",
                VERSION
        );
    }

    @Override
    public Collection<WorkItemTypeDescriptor> workItemTypes() {
        return List.of(
                new WorkItemTypeDescriptor(
                        "construction.work-package",
                        "Construction Work Package",
                        "Construction-owned package of executable site work.",
                        WORK_CAPABILITIES
                ),
                new WorkItemTypeDescriptor(
                        "construction.activity",
                        "Construction Activity",
                        "Construction-owned measurable activity within a work package.",
                        WORK_CAPABILITIES
                )
        );
    }
}
