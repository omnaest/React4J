package org.omnaest.react4j;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Profiles;
import org.springframework.mock.env.MockEnvironment;

/**
 * Plan-372 B1, acceptance criterion 8, extended by D1 with {@link TemplateGalleryUI} and by R3-Y (defect 57061994) with the opt-in of {@link MockUI}: the page
 * providers of this application claim its one default context path, so which of them are instantiated under each combination of the selecting profiles is
 * decided by the {@link Profile} expressions alone, and in every combination exactly one provider claims the path. {@link ComponentShowcaseUI} is the default
 * one: before R3-Y {@link MockUI} claimed the same path under the same expression and the first one initialised won, by bean order and not by declaration.
 * Now {@link MockUI} is served only under its own profile ({@value MockUI#PROFILE}), and the showcase gives way to it there; the older selecting profiles
 * ({@code treeTableFullWindow}, {@code pageWalkingSkeleton}, {@code templates}) still win over it, as they win over the showcase.
 * The J-lite harness added {@link JLiteUI} under {@code jlite}, which yields to all four of them in the same way (only the showcase needed a {@code !jlite}).
 * <p>
 * Evaluates the real annotations of the real classes against an environment with the given active profiles.
 */
public class PageProviderProfileExclusivityTest
{
    private static final List<Class<?>> PROVIDERS = List.of(ComponentShowcaseUI.class, MockUI.class, TreeTableFullWindowUI.class, PageWalkingSkeletonUI.class,
                                                            TemplateGalleryUI.class, JLiteUI.class, SectionWalkingSkeletonUI.class);

    private static Set<String> claimants(String... activeProfiles)
    {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(activeProfiles);
        return PROVIDERS.stream()
                        .filter(provider -> environment.acceptsProfiles(Profiles.of(provider.getAnnotation(Profile.class)
                                                                                            .value())))
                        .map(Class::getSimpleName)
                        .collect(Collectors.toCollection(java.util.TreeSet::new));
    }

    /**
     * Plan-372 R3-Y, defect 57061994: the showcase is the only claimant of the default path where it serves today (no selecting profile active). Shown red
     * before the fix: the claimants were both showcase providers.
     */
    @Test
    public void testWithoutTheSelectingProfilesTheShowcaseIsTheOnlyClaimant()
    {
        assertEquals(Set.of("ComponentShowcaseUI"), claimants());
    }

    /**
     * Plan-372 R3-Y: the mock provider is opt-in, and when it is opted in it is the only claimant, so the tie is gone in this combination as well
     */
    @Test
    public void testTheMockUiProfileSelectsOnlyTheMockUi()
    {
        assertEquals(Set.of("MockUI"), claimants(MockUI.PROFILE));
    }

    /**
     * Plan-372 R3-Y: the three older selecting profiles keep precedence over the opt-in of the mock provider, so no combination has two claimants
     */
    @Test
    public void testTheOlderSelectingProfilesStillWinOverTheMockUiProfile()
    {
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(MockUI.PROFILE, "treeTableFullWindow"));
        assertEquals(Set.of("PageWalkingSkeletonUI"), claimants(MockUI.PROFILE, PageWalkingSkeletonUI.PROFILE));
        assertEquals(Set.of("TemplateGalleryUI"), claimants(MockUI.PROFILE, TemplateGalleryUI.PROFILE));
    }

    @Test
    public void testTheTreeTableProfileStillSelectsOnlyTheTreeTablePage()
    {
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants("treeTableFullWindow"));
    }

    @Test
    public void testThePageProfileSelectsOnlyTheWalkingSkeleton()
    {
        assertEquals(Set.of("PageWalkingSkeletonUI"), claimants(PageWalkingSkeletonUI.PROFILE));
    }

    @Test
    public void testBothProfilesTogetherStillLeaveExactlyOneClaimantTheTreeTablePage()
    {
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(PageWalkingSkeletonUI.PROFILE, "treeTableFullWindow"));
    }

    /**
     * Plan-372 D1: the template gallery is the only claimant under its profile. Shown red by removing the {@code !templates} negation from either showcase
     * provider.
     */
    @Test
    public void testTheTemplatesProfileSelectsOnlyTheTemplateGallery()
    {
        assertEquals(Set.of("TemplateGalleryUI"), claimants(TemplateGalleryUI.PROFILE));
    }

    /**
     * The older selecting profiles keep precedence over "templates": a combination one of them was already in still has exactly the claimant it had.
     */
    @Test
    public void testTheOlderSelectingProfilesStillWinWhenCombinedWithTheTemplatesProfile()
    {
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(TemplateGalleryUI.PROFILE, "treeTableFullWindow"));
        assertEquals(Set.of("PageWalkingSkeletonUI"), claimants(TemplateGalleryUI.PROFILE, PageWalkingSkeletonUI.PROFILE));
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(TemplateGalleryUI.PROFILE, PageWalkingSkeletonUI.PROFILE, "treeTableFullWindow"));
    }

    /**
     * Plan-372 J-lite harness: the {@code jlite} provider is the only claimant under its profile. Shown red while the showcase did not carry
     * {@code !jlite} (both claimed the path).
     */
    @Test
    public void testTheJLiteProfileSelectsOnlyTheJLiteProvider()
    {
        assertEquals(Set.of("JLiteUI"), claimants(JLiteUI.PROFILE));
    }

    /**
     * Plan-372 J-lite harness: {@code jlite} yields to every other selecting profile, as {@code templates} and {@code mockUI} yield to the older ones, so a
     * combination that was already in use still has the claimant it had. A stray {@code jlite} cannot take over a screen that another profile selected.
     */
    @Test
    public void testEveryOtherSelectingProfileWinsOverTheJLiteProfile()
    {
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(JLiteUI.PROFILE, "treeTableFullWindow"));
        assertEquals(Set.of("PageWalkingSkeletonUI"), claimants(JLiteUI.PROFILE, PageWalkingSkeletonUI.PROFILE));
        assertEquals(Set.of("TemplateGalleryUI"), claimants(JLiteUI.PROFILE, TemplateGalleryUI.PROFILE));
        assertEquals(Set.of("MockUI"), claimants(JLiteUI.PROFILE, MockUI.PROFILE));
    }

    /**
     * Plan-372 K10a: the section walking skeleton is the only claimant under its profile, and it yields to the older selecting profiles, so that no
     * combination that was already in use changes its claimant. The fixture profile selects nothing by itself.
     */
    @Test
    public void testTheSectionProfileSelectsOnlyTheSectionSkeletonAndYieldsToTheOlderSelectingProfiles()
    {
        assertEquals(Set.of("SectionWalkingSkeletonUI"), claimants(SectionWalkingSkeletonUI.PROFILE));
        assertEquals(Set.of("SectionWalkingSkeletonUI"), claimants(SectionWalkingSkeletonUI.PROFILE, SectionWalkingSkeletonUI.FIXTURE_PROFILE, "theme-tabler"));
        assertEquals(Set.of("SectionWalkingSkeletonUI"), claimants(SectionWalkingSkeletonUI.PROFILE, MockUI.PROFILE, TemplateGalleryUI.PROFILE, JLiteUI.PROFILE));
        assertEquals(Set.of("PageWalkingSkeletonUI"), claimants(SectionWalkingSkeletonUI.PROFILE, PageWalkingSkeletonUI.PROFILE));
        assertEquals(Set.of("TreeTableFullWindowUI"), claimants(SectionWalkingSkeletonUI.PROFILE, "treeTableFullWindow"));
        assertEquals(claimants(), claimants(SectionWalkingSkeletonUI.FIXTURE_PROFILE));
    }
    @Test
    public void testUnrelatedProfilesChangeNothing()
    {
        assertEquals(Set.of("JLiteUI"), claimants(JLiteUI.PROFILE, "theme-tabler", "showcase-screenshot-isolated"));
        assertEquals(claimants(), claimants("theme-tabler", "theme-dark", "showcase-screenshot-isolated"));
        assertEquals(claimants(PageWalkingSkeletonUI.PROFILE), claimants(PageWalkingSkeletonUI.PROFILE, "theme-tabler"));
        assertEquals(claimants(TemplateGalleryUI.PROFILE), claimants(TemplateGalleryUI.PROFILE, "theme-tabler", "showcase-screenshot-isolated"));
        assertEquals(claimants(MockUI.PROFILE), claimants(MockUI.PROFILE, "theme-tabler", "showcase-screenshot-isolated"));
    }

    /**
     * Plan-372 R3-Y, extended by the J-lite harness: whatever the combination of the five selecting profiles, exactly one provider claims the default path,
     * so no tie can reappear
     */
    @Test
    public void testEveryCombinationOfTheSelectingProfilesHasExactlyOneClaimant()
    {
        List<String> selecting = List.of(MockUI.PROFILE, "treeTableFullWindow", PageWalkingSkeletonUI.PROFILE, TemplateGalleryUI.PROFILE, JLiteUI.PROFILE,
                                         SectionWalkingSkeletonUI.PROFILE);
        for (int mask = 0; mask < (1 << selecting.size()); mask++)
        {
            final int bits = mask;
            String[] active = java.util.stream.IntStream.range(0, selecting.size())
                                                        .filter(index -> (bits & (1 << index)) != 0)
                                                        .mapToObj(selecting::get)
                                                        .toArray(String[]::new);
            assertEquals(1, claimants(active).size(), "claimants under " + List.of(active) + " were " + claimants(active));
        }
    }
}
