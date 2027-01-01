package ataf.web.utils;

import ataf.web.model.AxeViolation;
import com.deque.html.axecore.results.CheckedNode;
import com.deque.html.axecore.results.Rule;
import java.util.ArrayList;
import java.util.List;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * Unit tests for the axe result mapping, impact filtering and report rendering of
 * {@link AxeCoreRunner}.
 * The browser interaction itself is thin enough to be covered by the module's Cucumber scenarios.
 */
public class AxeCoreRunnerTest {

    private static final List<AxeViolation> SAMPLE = sampleViolations();

    private static List<AxeViolation> sampleViolations() {
        List<Rule> rules = new ArrayList<>();
        rules.add(rule("color-contrast", "serious", "Elements must meet color contrast ratio requirements",
                "https://dequeuniversity.com/rules/axe/4.10/color-contrast", "#login-button", "Fix the contrast"));
        rules.add(rule("label", "critical", "Form elements must have labels",
                "https://dequeuniversity.com/rules/axe/4.10/label", "#username", "Add a label", "#password"));
        rules.add(rule("meta-viewport", null, "Zooming and scaling must not be disabled",
                "https://dequeuniversity.com/rules/axe/4.10/meta-viewport", "meta[name=viewport]", ""));
        return AxeCoreRunner.toViolations(rules);
    }

    private static Rule rule(
            String id, String impact, String help, String helpUrl, String target, String failureSummary, String... moreTargets) {
        Rule rule = new Rule();
        rule.setId(id);
        rule.setImpact(impact);
        rule.setHelp(help);
        rule.setHelpUrl(helpUrl);
        List<CheckedNode> nodes = new ArrayList<>();
        nodes.add(node(target, failureSummary));
        for (String next : moreTargets) {
            nodes.add(node(next, failureSummary));
        }
        rule.setNodes(nodes);
        return rule;
    }

    private static CheckedNode node(String target, String failureSummary) {
        CheckedNode node = new CheckedNode();
        node.setTarget(List.of(target));
        node.setFailureSummary(failureSummary);
        return node;
    }

    @Test
    public void mapsEveryViolationAndSortsWorstFirst() {
        List<AxeViolation> violations = SAMPLE;
        Assert.assertEquals(violations.size(), 3);
        Assert.assertEquals(violations.get(0).id(), "label");
        Assert.assertEquals(violations.get(0).impact(), "critical");
        Assert.assertEquals(violations.get(0).targets(), List.of("#username", "#password"));
        Assert.assertEquals(violations.get(1).id(), "color-contrast");
        Assert.assertEquals(violations.get(2).impact(), "minor", "an axe result without an impact is treated as minor");
    }

    @Test
    public void filtersByImpactAtLeast() {
        List<AxeViolation> violations = SAMPLE;
        Assert.assertEquals(AxeCoreRunner.withImpactAtLeast(violations, "critical").size(), 1);
        Assert.assertEquals(AxeCoreRunner.withImpactAtLeast(violations, "serious").size(), 2);
        Assert.assertEquals(AxeCoreRunner.withImpactAtLeast(violations, "minor").size(), 3);
        Assert.assertEquals(AxeCoreRunner.withImpactAtLeast(violations, "CRITICAL").size(), 1, "impact is case-insensitive");
    }

    @Test
    public void unknownMinImpactKeepsEverythingSoATypoCannotPassSilently() {
        List<AxeViolation> violations = SAMPLE;
        Assert.assertEquals(AxeCoreRunner.withImpactAtLeast(violations, "critcial").size(), 3);
    }

    @Test
    public void rendersAReadableReport() {
        String report = AxeCoreRunner.formatReport(SAMPLE);
        Assert.assertTrue(report.contains("axe-core accessibility violations: 3"));
        Assert.assertTrue(report.contains("[critical] label"));
        Assert.assertTrue(report.contains("element: #username"));
        Assert.assertTrue(report.contains("https://dequeuniversity.com/rules/axe/4.10/label"));
    }

}
