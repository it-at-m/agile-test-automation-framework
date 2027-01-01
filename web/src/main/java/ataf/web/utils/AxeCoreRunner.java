package ataf.web.utils;

import ataf.web.controls.FrameControls;
import ataf.web.model.AxeViolation;
import com.deque.html.axecore.results.CheckedNode;
import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.results.Rule;
import com.deque.html.axecore.selenium.AxeBuilder;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.openqa.selenium.WebDriver;

/**
 * Runs the axe-core accessibility engine against the page that is currently open in the browser.
 * The axe script is supplied by the Deque axe-core Selenium dependency and injected through
 * Selenium, so the check works on any page the suite already navigated to.
 */
public class AxeCoreRunner {
    private static final List<String> IMPACT_ORDER = List.of("minor", "moderate", "serious", "critical");

    private final WebDriver driver;

    public AxeCoreRunner(WebDriver driver) {
        this.driver = driver;
    }

    /**
     * Analyzes the current page and returns every violation axe found, worst impact first.
     *
     * @param runOnlyTags WCAG tags to restrict the run to (for example {@code wcag2a}); empty means
     *            the axe default rule set
     * @param disabledRules axe rule ids to skip; empty means none
     */
    public List<AxeViolation> analyze(Set<String> runOnlyTags, Set<String> disabledRules) {
        AxeBuilder builder = new AxeBuilder();
        if (runOnlyTags != null && !runOnlyTags.isEmpty()) {
            builder.withTags(List.copyOf(runOnlyTags));
        }
        if (disabledRules != null && !disabledRules.isEmpty()) {
            builder.disableRules(List.copyOf(disabledRules));
        }

        Duration scriptTimeout = driver.manage().timeouts().getScriptTimeout();
        Duration pageLoadTimeout = driver.manage().timeouts().getPageLoadTimeout();
        builder.setTimeout((int) Math.max(1, scriptTimeout.toSeconds()));
        try {
            Results results = builder.analyze(driver);
            if (results.isErrored()) {
                throw new IllegalStateException("axe-core could not analyze the page: " + results.getErrorMessage());
            }
            return toViolations(results.getViolations());
        } finally {
            driver.manage().timeouts().scriptTimeout(scriptTimeout);
            driver.manage().timeouts().pageLoadTimeout(pageLoadTimeout);
            // The analysis can leave the driver outside a previously selected iframe, so the cached
            // frame is dropped and the next switchToFrame re-enters it.
            FrameControls.setCurrentFrameUnknown();
        }
    }

    static List<AxeViolation> toViolations(List<Rule> rules) {
        List<AxeViolation> violations = new ArrayList<>();
        if (rules == null) {
            return violations;
        }
        for (Rule rule : rules) {
            List<String> targets = new ArrayList<>();
            String failureSummary = "";
            for (CheckedNode node : rule.getNodes()) {
                Object target = node.getTarget();
                if (target instanceof List<?> selectors) {
                    selectors.forEach(selector -> targets.add(String.valueOf(selector)));
                } else if (target != null) {
                    targets.add(String.valueOf(target));
                }
                if (failureSummary.isBlank() && node.getFailureSummary() != null) {
                    failureSummary = node.getFailureSummary();
                }
            }
            String impact = rule.getImpact();
            violations.add(new AxeViolation(
                    rule.getId(), impact == null || impact.isBlank() ? "minor" : impact,
                    rule.getHelp(), rule.getHelpUrl(), targets, failureSummary));
        }
        violations.sort(Comparator.comparingInt(violation -> -IMPACT_ORDER.indexOf(violation.impact().toLowerCase(Locale.ROOT))));
        return violations;
    }

    /**
     * Keeps only the violations whose impact is at least {@code minImpact}. An unknown
     * {@code minImpact} keeps everything, so a typo in a feature file can never silently pass.
     */
    public static List<AxeViolation> withImpactAtLeast(List<AxeViolation> violations, String minImpact) {
        int minimum = IMPACT_ORDER.indexOf(String.valueOf(minImpact).toLowerCase(Locale.ROOT));
        return violations.stream()
                .filter(violation -> IMPACT_ORDER.indexOf(String.valueOf(violation.impact()).toLowerCase(Locale.ROOT)) >= minimum)
                .toList();
    }

    /** Renders the violations as the plain text report that gets attached to the Cucumber report. */
    public static String formatReport(List<AxeViolation> violations) {
        StringBuilder report = new StringBuilder("axe-core accessibility violations: " + violations.size()).append(System.lineSeparator());
        for (AxeViolation violation : violations) {
            report.append(System.lineSeparator())
                    .append("- [").append(violation.impact()).append("] ").append(violation.id()).append(": ").append(violation.help())
                    .append(System.lineSeparator())
                    .append("  help: ").append(violation.helpUrl()).append(System.lineSeparator());
            violation.targets().forEach(target -> report.append("  element: ").append(target).append(System.lineSeparator()));
            if (violation.failureSummary() != null && !violation.failureSummary().isBlank()) {
                report.append("  how to fix: ").append(violation.failureSummary().replace('\n', ' ')).append(System.lineSeparator());
            }
        }
        return report.toString();
    }

}
