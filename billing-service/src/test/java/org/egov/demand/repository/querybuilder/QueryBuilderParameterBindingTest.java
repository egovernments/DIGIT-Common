package org.egov.demand.repository.querybuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.egov.demand.model.BusinessServiceDetail;
import org.egov.demand.model.TaxHeadMasterCriteria;
import org.egov.demand.model.TaxPeriod;
import org.egov.demand.model.enums.PeriodCycle;
import org.egov.demand.web.contract.BusinessServiceDetailCriteria;
import org.egov.demand.web.contract.TaxPeriodCriteria;
import org.egov.tracer.model.CustomException;
import org.junit.jupiter.api.Test;

/**
 * Checks that the query builders pass search values as bind parameters and
 * that every placeholder in the generated SQL has a matching value.
 */
class QueryBuilderParameterBindingTest {

	private static final String QUOTED_VALUE = "x' OR '1'='1";

	private static Set<String> setOf(String... values) {
		Set<String> set = new LinkedHashSet<>();
		Collections.addAll(set, values);
		return set;
	}

	private static int placeholderCount(String query) {
		return query.length() - query.replace("?", "").length();
	}

	@Test
	void demandQueryForConsumerCodesBindsBusinessService() {
		Map<String, Set<String>> businessConsumerCodes = new LinkedHashMap<>();
		businessConsumerCodes.put(QUOTED_VALUE, setOf("CC-1", "CC-2"));
		List<Object> params = new ArrayList<>();

		String query = new DemandQueryBuilder().getDemandQueryForConsumerCodes(businessConsumerCodes, params, "pb.amritsar");

		assertFalse(query.contains(QUOTED_VALUE));
		assertTrue(query.endsWith("AND ( (dmd.businessservice=? AND dmd.consumercode IN ( ? , ? )) ) "));
		assertEquals(List.of("pb.amritsar", QUOTED_VALUE, "CC-1", "CC-2"), params);
		assertEquals(placeholderCount(query), params.size());
	}

	@Test
	void demandQueryForConsumerCodesKeepsTenantFilterOnEveryBusinessService() {
		Map<String, Set<String>> businessConsumerCodes = new LinkedHashMap<>();
		businessConsumerCodes.put("PT", setOf("CC-1"));
		businessConsumerCodes.put("WS", setOf("CC-2"));
		List<Object> params = new ArrayList<>();

		String query = new DemandQueryBuilder().getDemandQueryForConsumerCodes(businessConsumerCodes, params, "pb.amritsar");

		assertTrue(query.contains("dmd.tenantid=? AND dmd.status='ACTIVE' AND ( "
				+ "(dmd.businessservice=? AND dmd.consumercode IN ( ? )) OR "
				+ "(dmd.businessservice=? AND dmd.consumercode IN ( ? )) ) "));
		assertEquals(List.of("pb.amritsar", "PT", "CC-1", "WS", "CC-2"), params);
		assertEquals(placeholderCount(query), params.size());
	}

	@Test
	void businessServiceSearchBindsCollections() {
		BusinessServiceDetailCriteria criteria = BusinessServiceDetailCriteria.builder().tenantId("pb")
				.businessService(setOf(QUOTED_VALUE, "PT")).id(setOf("1")).build();
		List<Object> params = new ArrayList<>();

		String query = new BusinessServDetailQueryBuilder().prepareSearchQuery(criteria, params);

		assertFalse(query.contains(QUOTED_VALUE));
		assertTrue(query.endsWith(" WHERE businessservice.tenantId = ? AND businessservice.businessservice IN  (?,?)"
				+ " AND businessservice.id IN  (?)"));
		assertEquals(List.of("pb", QUOTED_VALUE, "PT", "1"), params);
		assertEquals(placeholderCount(query), params.size());
	}

	@Test
	void businessServiceSearchRequiresTenant() {
		BusinessServDetailQueryBuilder builder = new BusinessServDetailQueryBuilder();
		assertThrows(CustomException.class, () -> builder
				.prepareSearchQuery(BusinessServiceDetailCriteria.builder().businessService(setOf("PT")).build(), new ArrayList<>()));
		assertThrows(CustomException.class, () -> builder
				.prepareSearchQuery(BusinessServiceDetailCriteria.builder().tenantId(" ").build(), new ArrayList<>()));

		List<Object> params = new ArrayList<>();
		String query = builder.prepareSearchQuery(BusinessServiceDetailCriteria.builder().tenantId("pb").build(), params);
		assertTrue(query.endsWith(" WHERE businessservice.tenantId = ?"));
		assertEquals(List.of("pb"), params);
	}

	@Test
	void businessServiceValidationBindsValues() {
		BusinessServiceDetail detail = BusinessServiceDetail.builder().id("1").tenantId("pb").businessService(QUOTED_VALUE)
				.build();
		List<Object> params = new ArrayList<>();

		String query = new BusinessServDetailQueryBuilder().prepareQueryForValidation(Collections.singletonList(detail),
				"edit", params);

		assertFalse(query.contains(QUOTED_VALUE));
		assertEquals("SELECT EXISTS (SELECT * FROM {schema}.EGBS_BUSINESS_SERVICE_DETAILS businessservice WHERE "
				+ "(businessservice.businessservice = ? AND businessservice.id != ? AND businessservice.tenantId = ?))",
				query);
		assertEquals(List.of(QUOTED_VALUE, "1", "pb"), params);
		assertEquals(placeholderCount(query), params.size());
	}

	@Test
	void businessServiceValidationAcceptsBackslashAndMissingTenant() {
		BusinessServiceDetail detail = BusinessServiceDetail.builder().businessService("PT\\WATER").build();
		List<Object> params = new ArrayList<>();

		String query = new BusinessServDetailQueryBuilder().prepareQueryForValidation(Collections.singletonList(detail),
				"create", params);

		assertTrue(query.endsWith("WHERE (businessservice.businessservice = ?))"));
		assertEquals(List.of("PT\\WATER"), params);
	}

	@Test
	void taxPeriodSearchBindsCollectionsInQueryOrder() {
		TaxPeriodCriteria criteria = TaxPeriodCriteria.builder().tenantId("pb").service(setOf(QUOTED_VALUE))
				.periodCycle(PeriodCycle.ANNUAL).fromDate(10L).toDate(20L).id(setOf("7")).build();
		List<Object> params = new ArrayList<>();

		String query = new TaxPeriodQueryBuilder().prepareSearchQuery(criteria, params);

		assertFalse(query.contains(QUOTED_VALUE));
		assertEquals(placeholderCount(query), params.size());
		String cycle = PeriodCycle.ANNUAL.toString();
		assertEquals(List.of("pb", QUOTED_VALUE, cycle, // outer filters
				"pb", 10L, QUOTED_VALUE, cycle, // CASE WHEN sub-query
				"pb", 10L, QUOTED_VALUE, cycle, // THEN sub-query
				"pb", // ELSE sub-query
				"pb", 20L, QUOTED_VALUE, cycle, // todate sub-query
				"7"), params);
	}

	@Test
	void taxPeriodSearchRequiresTenant() {
		TaxPeriodQueryBuilder builder = new TaxPeriodQueryBuilder();
		assertThrows(CustomException.class,
				() -> builder.prepareSearchQuery(TaxPeriodCriteria.builder().code("Q1").build(), new ArrayList<>()));
		assertThrows(CustomException.class,
				() -> builder.prepareSearchQuery(TaxPeriodCriteria.builder().tenantId("").code("Q1").build(), new ArrayList<>()));
	}

	@Test
	void taxPeriodValidationBindsValues() {
		TaxPeriod taxPeriod = new TaxPeriod("1", "pb", 10L, 20L, PeriodCycle.ANNUAL, QUOTED_VALUE, "it's", "2024-25", null);
		List<Object> params = new ArrayList<>();

		String query = new TaxPeriodQueryBuilder().prepareQueryForValidation(Collections.singletonList(taxPeriod), "edit",
				params);

		assertFalse(query.contains(QUOTED_VALUE));
		assertFalse(query.contains("it's"));
		assertEquals("SELECT EXISTS (SELECT * FROM {schema}.egbs_taxperiod taxperiod WHERE (taxperiod.service = ?"
				+ " AND taxperiod.code = ? AND taxperiod.id != ? AND taxperiod.tenantId = ?"
				+ " AND ((? BETWEEN fromdate AND todate OR ? BETWEEN fromdate AND todate)"
				+ " OR (fromdate BETWEEN ? AND ? OR todate BETWEEN ? AND ?))))", query);
		assertEquals(List.of(QUOTED_VALUE, "it's", "1", "pb", 10L, 20L, 10L, 20L, 10L, 20L), params);
		assertEquals(placeholderCount(query), params.size());
	}

	@Test
	void taxPeriodValidationToleratesMissingDatesAndTenant() {
		TaxPeriod taxPeriod = new TaxPeriod(null, null, null, null, PeriodCycle.ANNUAL, "PT", "pb\\x", null, null);
		List<Object> params = new ArrayList<>();

		String query = new TaxPeriodQueryBuilder().prepareQueryForValidation(Collections.singletonList(taxPeriod), "create",
				params);

		assertTrue(query.endsWith("WHERE (taxperiod.service = ? AND taxperiod.code = ?))"));
		assertEquals(List.of("PT", "pb\\x"), params);
	}

	@Test
	void taxHeadSearchBindsIdsAndCodes() {
		TaxHeadMasterCriteria byId = TaxHeadMasterCriteria.builder().tenantId("pb").service("PT").id(setOf(QUOTED_VALUE, "2"))
				.code(setOf()).category("TAX").build();
		List<Object> idParams = new ArrayList<>();
		String idQuery = new TaxHeadMasterQueryBuilder().getQuery(byId, idParams);

		assertFalse(idQuery.contains(QUOTED_VALUE));
		assertTrue(idQuery.contains(" AND taxhead.id IN (?,?) AND taxhead.category = ?"));
		assertEquals(List.of("pb", "PT", QUOTED_VALUE, "2", "TAX"), idParams);
		assertEquals(placeholderCount(idQuery), idParams.size());

		TaxHeadMasterCriteria byCode = TaxHeadMasterCriteria.builder().tenantId("pb").id(setOf()).code(setOf(QUOTED_VALUE))
				.build();
		List<Object> codeParams = new ArrayList<>();
		String codeQuery = new TaxHeadMasterQueryBuilder().getQuery(byCode, codeParams);

		assertFalse(codeQuery.contains(QUOTED_VALUE));
		assertTrue(codeQuery.contains(" AND taxhead.code IN (?)"));
		assertEquals(List.of("pb", QUOTED_VALUE), codeParams);
		assertEquals(placeholderCount(codeQuery), codeParams.size());
	}

	@Test
	void taxHeadSearchAlwaysBindsTenantPlaceholder() {
		List<Object> params = new ArrayList<>();
		String query = new TaxHeadMasterQueryBuilder()
				.getQuery(TaxHeadMasterCriteria.builder().id(setOf()).code(setOf()).build(), params);

		assertFalse(query.contains("LIMIT"));
		assertEquals(1, params.size());
		assertEquals(placeholderCount(query), params.size());
	}
}
