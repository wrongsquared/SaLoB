package com.salob.user_service.openapi;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RestController;

/**
 * Guards the OpenAPI snapshot against a silent omission.
 *
 * <p>
 * {@code @WebMvcTest(controllers = ...)} does NOT scan for controllers: it
 * registers only the classes you list. A new controller that is never added
 * there simply never appears in the snapshot — and the snapshot test still
 * passes. This test fails loudly when that happens.
 */
class ControllerCoverageTest {

	private static final String BASE_PACKAGE = "com.salob.user_service";

	@Test
	void everyRestControllerIsIncludedInTheSnapshotTest() throws ClassNotFoundException {
		Set<Class<?>> found = new TreeSet<>(Comparator.comparing(Class::getName));
		found.addAll(scanRestControllers());

		Set<Class<?>> listed = Set.of(OpenApiSnapshotTest.class.getAnnotation(WebMvcTest.class).controllers());

		Set<Class<?>> missing = new TreeSet<>(Comparator.comparing(Class::getName));
		missing.addAll(found);
		missing.removeAll(listed);

		assertTrue(missing.isEmpty(),
				() -> "These @RestController classes exist but are NOT listed in "
						+ "@WebMvcTest(controllers = ...) on OpenApiSnapshotTest.\n"
						+ "They will be SILENTLY MISSING from contracts/user-service/openapi.json.\n"
						+ "Add them to the annotation:\n  "
						+ missing.stream().map(Class::getName).collect(Collectors.joining("\n  ")));
	}

	private static Set<Class<?>> scanRestControllers() {
		var scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

		return scanner.findCandidateComponents(BASE_PACKAGE).stream().map(bd -> {
			try {
				return Class.forName(bd.getBeanClassName());
			} catch (ClassNotFoundException e) {
				throw new IllegalStateException("Scanned class not loadable: " + bd.getBeanClassName(), e);
			}
		}).collect(Collectors.toSet());
	}
}
