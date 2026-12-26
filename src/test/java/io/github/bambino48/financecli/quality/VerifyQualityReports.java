package io.github.bambino48.financecli.quality;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Validates the evidence produced by the active Maven quality checks. */
public final class VerifyQualityReports {
    private VerifyQualityReports() {}

    public static void main(String[] args) throws Exception {
        var directory = Path.of(args[0]);
        var buildStart = Instant.parse(args[1]);
        int unitTests = verifyUnitTests(directory.resolve("surefire-reports"), buildStart);
        var coverage = report(directory.resolve("site/jacoco/jacoco.xml"), "report", buildStart);
        requireCoverage(coverage, "INSTRUCTION", 95);
        requireCoverage(coverage, "LINE", 95);
        requireCoverage(coverage, "BRANCH", 90);

        var style = report(directory.resolve("checkstyle-result.xml"), "checkstyle", buildStart);
        require(style.getElementsByTagName("file").getLength() > 0, "Checkstyle did not inspect any files");
        require(style.getElementsByTagName("error").getLength() == 0, "Checkstyle reported violations");

        if (Boolean.parseBoolean(args[2])) {
            var integration =
                    report(directory.resolve("failsafe-reports/failsafe-summary.xml"), "failsafe-summary", buildStart);
            require(
                    result(integration, "failures") == 0 && result(integration, "errors") == 0,
                    "Integration test failures or errors");
            require(
                    result(integration, "completed") > result(integration, "skipped"),
                    "No integration tests completed");
        }
        if (Boolean.parseBoolean(args[3])) {
            var mutations = report(directory.resolve("pit-reports/mutations.xml"), "mutations", buildStart)
                    .getElementsByTagName("mutation");
            require(mutations.getLength() > 0, "PIT did not report any mutations");
            for (int index = 0; index < mutations.getLength(); index++) {
                var mutation = (Element) mutations.item(index);
                require(
                        Set.of("KILLED", "SURVIVED", "NO_COVERAGE", "EQUIVALENT")
                                .contains(mutation.getAttribute("status")),
                        "PIT reported an incomplete or failed mutation");
            }
        }
        System.out.println("FINANCE-QG-001 evidence verified (" + unitTests + " unit tests executed).");
    }

    private static int verifyUnitTests(Path directory, Instant buildStart) throws Exception {
        int executed = 0;
        try (var reports = Files.newDirectoryStream(directory, "TEST-*.xml")) {
            for (var path : reports) {
                var suite = report(path, "testsuite", buildStart);
                require(
                        count(suite.getAttribute("failures")) == 0 && count(suite.getAttribute("errors")) == 0,
                        path.getFileName() + " reports test failures or errors");
                int tests = count(suite.getAttribute("tests"));
                int skipped = count(suite.getAttribute("skipped"));
                require(
                        tests >= skipped
                                && tests
                                        == suite.getElementsByTagName("testcase")
                                                .getLength(),
                        path.getFileName() + " has inconsistent test counts");
                executed = Math.addExact(executed, tests - skipped);
            }
        }
        require(executed > 0, "No unit tests completed");
        return executed;
    }

    private static void requireCoverage(Element coverage, String type, int minimum) {
        for (Node node = coverage.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element counter
                    && counter.getTagName().equals("counter")
                    && counter.getAttribute("type").equals(type)) {
                var covered = BigDecimal.valueOf(count(counter.getAttribute("covered")));
                var total = covered.add(BigDecimal.valueOf(count(counter.getAttribute("missed"))));
                require(
                        total.signum() > 0
                                && covered.movePointRight(2).compareTo(total.multiply(BigDecimal.valueOf(minimum)))
                                        >= 0,
                        "JaCoCo " + type + " coverage is below " + minimum + "% or has no data");
                return;
            }
        }
        throw new IllegalStateException("Missing JaCoCo " + type + " coverage counter");
    }

    private static int result(Element element, String tag) {
        var nodes = element.getElementsByTagName(tag);
        require(nodes.getLength() == 1, "Missing or duplicate integration summary field " + tag);
        return count(nodes.item(0).getTextContent().trim());
    }

    private static int count(String value) {
        int result = Integer.parseInt(value);
        require(result >= 0, "Negative report counter");
        return result;
    }

    private static Element report(Path path, String root, Instant buildStart) throws Exception {
        if (!Files.isRegularFile(path)
                || Files.getLastModifiedTime(path).toInstant().isBefore(buildStart)) {
            throw new IOException("Missing or stale quality report: " + path);
        }
        var factory = DocumentBuilderFactory.newDefaultInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        try (var input = Files.newInputStream(path)) {
            var element = factory.newDocumentBuilder().parse(input).getDocumentElement();
            require(element.getTagName().equals(root), "Invalid quality report root: " + path);
            return element;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
