package org.cytoscape.webservice.psicquic.mapper;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.StringReader;

import org.cytoscape.model.CyNetwork;
import org.cytoscape.model.CyNetworkFactory;
import org.cytoscape.model.CyNode;
import org.cytoscape.model.NetworkTestSupport;
import org.cytoscape.service.util.CyServiceRegistrar;
import org.junit.Before;
import org.junit.Test;

import psidev.psi.mi.tab.PsimiTabReader;
import uk.ac.ebi.enfin.mi.cluster.InteractionCluster;

/** The names shown on the nodes, using rows from BioGRID and IntAct (shortened). */
public class NodeLabelTest {

	private static final String BIOGRID = String.join("\t",
			"entrez gene/locuslink:675",
			"entrez gene/locuslink:39203",
			"biogrid:107142|entrez gene/locuslink:BRCA2|entrez gene/locuslink:RP11-298P3.4|refseq:NP_000050",
			"biogrid:64560|entrez gene/locuslink:\"E(z)\"|entrez gene/locuslink:Dmel_CG6502",
			"entrez gene/locuslink:BRCC2(gene name synonym)|entrez gene/locuslink:FAD(gene name synonym)"
					+ "|entrez gene/locuslink:FANCD1(gene name synonym)",
			"entrez gene/locuslink:\"l(3)1902\"(gene name synonym)|entrez gene/locuslink:\"Su(z)301\"(gene name synonym)",
			"psi-mi:\"MI:0428\"(imaging technique)", "\"Sanchez H (2017)\"", "pubmed:28168276",
			"taxid:9606", "taxid:7227", "psi-mi:\"MI:0403\"(colocalization)", "psi-mi:\"MI:0463\"(biogrid)",
			"biogrid:2573145", "-");

	private static final String INTACT = String.join("\t",
			"uniprotkb:P42124",
			"uniprotkb:Q9NJG9",
			"intact:EBI-112315|uniprotkb:Q9VTA3",
			"intact:EBI-117801|uniprotkb:Q9VP87",
			"psi-mi:ez_drome(display_long)|uniprotkb:KMT6(gene name synonym)|uniprotkb:\"E(z)\"(gene name)"
					+ "|psi-mi:\"E(z)\"(display_short)",
			"psi-mi:suz12_drome(display_long)|uniprotkb:\"Su(z)12\"(gene name)|uniprotkb:CG8013(orf name)",
			"psi-mi:\"MI:0007\"(anti tag coimmunoprecipitation)", "Mueller et al. (2002)", "pubmed:12408864",
			"taxid:7227(drome)", "taxid:7227(drome)", "psi-mi:\"MI:0915\"(physical association)",
			"psi-mi:\"MI:0469\"(IntAct)", "intact:EBI-300326", "intact-miscore:0.75");

	private CyNetworkBuilder builder;

	@Before
	public void setUp() {
		final CyNetworkFactory networkFactory = new NetworkTestSupport().getNetworkFactory();
		final CyServiceRegistrar registrar = mock(CyServiceRegistrar.class);
		when(registrar.getService(CyNetworkFactory.class)).thenReturn(networkFactory);
		builder = new CyNetworkBuilder(registrar);
	}

	@Test
	public void usesTheOfficialSymbolFromBioGrid() throws Exception {
		final CyNetwork network = builder.buildNetwork(new BufferedReader(new StringReader(BIOGRID)), "BioGrid");

		assertEquals("BRCA2", label(network, "675"));
		assertEquals("E(z)", label(network, "39203"));
	}

	@Test
	public void usesTheOfficialSymbolFromBioGridWhenMerging() throws Exception {
		final InteractionCluster cluster = new InteractionCluster();
		cluster.setBinaryInteractionIterator(new PsimiTabReader().read(BIOGRID).iterator());
		cluster.setMappingIdDbNames("uniprotkb,chebi,ddbj/embl/genbank,ensembl,irefindex");
		cluster.runService();
		final CyNetwork network = builder.buildNetwork(cluster);

		assertEquals(2, network.getNodeCount());
		for (final CyNode node : network.getNodeList()) {
			final boolean human = network.getRow(node).getList("entrez gene/locuslink", String.class).contains("675");
			assertEquals(human ? "BRCA2" : "E(z)", label(network, node));
		}
	}

	@Test
	public void keepsParenthesesInGeneNames() throws Exception {
		final CyNetwork network = builder.buildNetwork(new BufferedReader(new StringReader(INTACT)), "IntAct");

		assertEquals("E(z)", label(network, "P42124"));
		assertEquals("Su(z)12", label(network, "Q9NJG9"));
	}

	@Test
	public void parsesQuotedParentheses() {
		assertParsed("uniprotkb:\"E(z)\"(gene name)", "uniprotkb", "E(z)", "gene name");
		assertParsed("entrez gene/locuslink:\"E(z)\"", "entrez gene/locuslink", "E(z)", null);
		assertParsed("interpro:IPR005123(\"2OG-Fe(II) oxygenase\")", "interpro", "IPR005123", "2OG-Fe(II) oxygenase");
	}

	@Test
	public void parsesOtherValuesAsBefore() {
		assertParsed("psi-mi:\"MI:0018\"(two hybrid)", "psi-mi", "MI:0018", "two hybrid");
		assertParsed("uniprotkb:P42124", "uniprotkb", "P42124", null);
		assertParsed("intact-miscore:0.75", "intact-miscore", "0.75", null);
		assertParsed("-", "-", null, null);
	}

	private static void assertParsed(final String entry, final String... expected) {
		assertArrayEquals(expected, new InteractionClusterMapper().parseValues(entry));
	}

	private static String label(final CyNetwork network, final String name) {
		return label(network, network.getNodeList().stream()
				.filter(node -> name.equals(network.getRow(node).get(CyNetwork.NAME, String.class))).findFirst().get());
	}

	private static String label(final CyNetwork network, final CyNode node) {
		return network.getRow(node).get(InteractionClusterMapper.PREDICTED_GENE_NAME, String.class);
	}
}
