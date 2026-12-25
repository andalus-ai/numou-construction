package tech.kayys.numou.construction.adapter.project;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.project.spi.extension.WorkItemCapability;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstructionProjectExtensionTest {

    @Test
    void declaresStableExtensionIdentity() {
        var descriptor = new ConstructionProjectExtension().descriptor();

        assertEquals("numou-construction", descriptor.extensionId());
        assertEquals("Numou Construction", descriptor.displayName());
        assertEquals("0.1.0-SNAPSHOT", descriptor.version());
    }

    @Test
    void contributesOnlyExecutableConstructionWbsTypes() {
        var types = new ConstructionProjectExtension().workItemTypes();

        assertEquals(
                Set.of("construction.work-package", "construction.activity"),
                types.stream().map(type -> type.typeKey()).collect(Collectors.toSet())
        );
        assertFalse(types.stream().anyMatch(type -> type.typeKey().equals("construction.phase")));
        assertFalse(types.stream().anyMatch(type -> type.typeKey().equals("construction.project")));
    }

    @Test
    void declaresGenericCapabilitiesWithoutExportingConstructionState() {
        var types = new ConstructionProjectExtension().workItemTypes();
        var expected = Set.of(
                WorkItemCapability.HIERARCHY,
                WorkItemCapability.SCHEDULING,
                WorkItemCapability.PROGRESS_TRACKING,
                WorkItemCapability.ASSIGNMENT,
                WorkItemCapability.DEPENDENCIES
        );

        assertTrue(types.stream().allMatch(type -> type.capabilities().equals(expected)));
        assertTrue(types.stream().allMatch(type -> !type.description().isBlank()));
    }
}
