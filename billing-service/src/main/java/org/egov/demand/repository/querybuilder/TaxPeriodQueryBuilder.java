/*
 * eGov suite of products aim to improve the internal efficiency,transparency,
 *    accountability and the service delivery of the government  organizations.
 *
 *     Copyright (C) <2015>  eGovernments Foundation
 *
 *     The updated version of eGov suite of products as by eGovernments Foundation
 *     is available at http://www.egovernments.org
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program. If not, see http://www.gnu.org/licenses/ or
 *     http://www.gnu.org/licenses/gpl.html .
 *
 *     In addition to the terms of the GPL license to be adhered to in using this
 *     program, the following additional terms are to be complied with:
 *
 *         1) All versions of this program, verbatim or modified must carry this
 *            Legal Notice.
 *
 *         2) Any misrepresentation of the origin of the material is prohibited. It
 *            is required that all modified versions of this material be marked in
 *            reasonable ways as different from the original version.
 *
 *         3) This license does not grant any rights to any user of the program
 *            with regards to rights under trademark law for use of the trade names
 *            or trademarks of eGovernments Foundation.
 *
 *   In case of any queries, you can reach eGovernments Foundation at contact@egovernments.org.
 */
package org.egov.demand.repository.querybuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.egov.demand.model.TaxPeriod;
import org.egov.demand.model.enums.PeriodCycle;
import org.egov.demand.repository.TaxPeriodRepository;
import org.egov.demand.web.contract.TaxPeriodCriteria;
import org.egov.tracer.model.CustomException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class TaxPeriodQueryBuilder {

    private static final Logger logger = LoggerFactory.getLogger(TaxPeriodRepository.class);

    private static final String BASE_QUERY = "SELECT * FROM {schema}.EGBS_TAXPERIOD taxperiod ";

    public final String insertQuery = "INSERT INTO {schema}.egbs_taxperiod(id, service, code, fromdate, todate,"
    		+ " financialyear, createddate,lastmodifieddate, createdby, lastmodifiedby, tenantid, periodcycle)"
    		+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);";

    public final String updateQuery="UPDATE {schema}.egbs_taxperiod SET service=?, code=?, fromdate=?, todate=?,"
    		+ " financialyear=?, lastmodifieddate=?, lastmodifiedby=?, tenantid=?,"
    		+ " periodcycle=? WHERE tenantid = ? and id = ? ";
    
    public final String PERIOD_VALIDATE_QUERY = "SELECT * FROM {schema}.egbs_taxperiod WHERE tenantId= ? AND service= ?"
    		+ " AND ( ? BETWEEN fromdate AND todate OR ? BETWEEN fromdate AND todate)"
    		+ " OR (fromdate BETWEEN ? AND ? OR todate BETWEEN ? AND ?);";
    
    public String prepareSearchQuery(final TaxPeriodCriteria taxPeriodCriteria, final List preparedStatementValues) {
        final StringBuilder selectQuery = new StringBuilder(BASE_QUERY);
        logger.info("prepareSearchQuery --> ");
        prepareWhereClause(selectQuery, preparedStatementValues, taxPeriodCriteria);
        logger.info("Search tax periods query from TaxPeriodQueryBuilder -> " + selectQuery);
        return selectQuery.toString();
    }

	private void prepareWhereClause(final StringBuilder selectQuery, final List<Object> preparedStatementValues,
                                    final TaxPeriodCriteria taxPeriodCriteria) {

		String tenantId = taxPeriodCriteria.getTenantId();
		// Searches are always scoped to one tenant; a blank tenantId must not widen the search to all tenants
		if (StringUtils.isBlank(tenantId))
			throw new CustomException("EG_BS_TENANTID_REQUIRED", "tenantId is mandatory for tax period search");

		List<String> conditions = new ArrayList<>();
		conditions.add("taxperiod.tenantId = ?");
		preparedStatementValues.add(tenantId);

        Set<String> service = taxPeriodCriteria.getService(); 
        if (service != null &&  !service.isEmpty()) {
            conditions.add("taxperiod.service IN " + getQueryForCollection(service, preparedStatementValues));
        }
        
        PeriodCycle periodCycle = taxPeriodCriteria.getPeriodCycle();
        if(periodCycle != null){
        	 conditions.add("taxperiod.periodcycle = ?");
             preparedStatementValues.add(periodCycle.toString());
        }
        
		if (taxPeriodCriteria.getFromDate() != null && taxPeriodCriteria.getToDate() != null) {
			if (service != null && !service.isEmpty() && service.size() == 1 && periodCycle!=null) {
				String servicePlaceholders = " (" + getPlaceholders(service.size()) + ")";
				conditions.add(
						"(fromdate >=  CASE WHEN ((SELECT fromdate FROM {schema}.egbs_taxperiod WHERE tenantId =? AND ( ? BETWEEN fromdate AND  todate)  "
								+ " AND service IN " + servicePlaceholders + " AND periodcycle=?) NOTNULL) "
								+ "THEN "
								+ "( SELECT fromdate FROM {schema}.egbs_taxperiod WHERE tenantId =? AND ( ? BETWEEN fromdate AND  todate)"
								+ " AND service IN "+ servicePlaceholders + " AND periodcycle=?) "
								+ "ELSE " 
								+ "(SELECT min(fromdate) FROM {schema}.egbs_taxperiod WHERE tenantId =?)"
								+ " END"
								+ " AND todate <= ( SELECT todate FROM {schema}.egbs_taxperiod WHERE tenantId = ? AND (? BETWEEN fromdate AND  todate) "
								+ " AND service IN " + servicePlaceholders + " AND periodcycle=?))");
				
				preparedStatementValues.add(tenantId);
				preparedStatementValues.add(taxPeriodCriteria.getFromDate());
				preparedStatementValues.addAll(service);
				preparedStatementValues.add(periodCycle.toString());
				preparedStatementValues.add(tenantId);
				preparedStatementValues.add(taxPeriodCriteria.getFromDate());
				preparedStatementValues.addAll(service);
				preparedStatementValues.add(periodCycle.toString());
				preparedStatementValues.add(tenantId);
				preparedStatementValues.add(tenantId);
				preparedStatementValues.add(taxPeriodCriteria.getToDate());
				preparedStatementValues.addAll(service);
				preparedStatementValues.add(periodCycle.toString());
			} else {
				conditions.add("taxperiod.fromdate >= ?");
				preparedStatementValues.add(taxPeriodCriteria.getFromDate());
				conditions.add("taxperiod.todate <= ?");
				preparedStatementValues.add(taxPeriodCriteria.getToDate());
			}
		}

        if (StringUtils.isNotBlank(taxPeriodCriteria.getCode())) {
            conditions.add("taxperiod.code = ?");
            preparedStatementValues.add(taxPeriodCriteria.getCode());
        }

        Set<String> ids = taxPeriodCriteria.getId();
        if (ids != null && !ids.isEmpty())
            conditions.add("taxperiod.id IN " + getQueryForCollection(ids, preparedStatementValues));
        
        if(taxPeriodCriteria.getDate()!=null){
        	conditions.add("taxperiod.fromdate <= ? and taxperiod.todate >= ?");
        	preparedStatementValues.add(taxPeriodCriteria.getDate());
        	preparedStatementValues.add(taxPeriodCriteria.getDate());
        }

        selectQuery.append(" WHERE ").append(String.join(" AND ", conditions));
    }

	/**
	 * Builds an EXISTS query that checks whether any of the given tax periods clash
	 * with an existing row (same keys and an overlapping date range). The values are
	 * added to preparedStatementValues in the order of the placeholders.
	 */
	public String prepareQueryForValidation(List<TaxPeriod> taxPeriodList, String mode,
			final List<Object> preparedStatementValues) {

		List<String> groups = new ArrayList<>();
		for (TaxPeriod taxPeriod : taxPeriodList) {

			List<String> conditions = new ArrayList<>();
			if (StringUtils.isNotBlank(taxPeriod.getService())) {
				conditions.add("taxperiod.service = ?");
				preparedStatementValues.add(taxPeriod.getService());
			}
			if (StringUtils.isNotBlank(taxPeriod.getCode())) {
				conditions.add("taxperiod.code = ?");
				preparedStatementValues.add(taxPeriod.getCode());
			}
			if ("edit".equalsIgnoreCase(mode)) {
				conditions.add("taxperiod.id != ?");
				preparedStatementValues.add(String.valueOf(taxPeriod.getId()));
			}
			if (StringUtils.isNotBlank(taxPeriod.getTenantId())) {
				conditions.add("taxperiod.tenantId = ?");
				preparedStatementValues.add(taxPeriod.getTenantId());
			}
			// from and to dates validation
			Long fromDate = taxPeriod.getFromDate();
			Long toDate = taxPeriod.getToDate();
			if (fromDate != null && toDate != null) {
				conditions.add("((? BETWEEN fromdate AND todate OR ? BETWEEN fromdate AND todate)"
						+ " OR (fromdate BETWEEN ? AND ? OR todate BETWEEN ? AND ?))");
				preparedStatementValues.add(fromDate);
				preparedStatementValues.add(toDate);
				preparedStatementValues.add(fromDate);
				preparedStatementValues.add(toDate);
				preparedStatementValues.add(fromDate);
				preparedStatementValues.add(toDate);
			}
			if (!conditions.isEmpty())
				groups.add("(" + String.join(" AND ", conditions) + ")");
		}
		String whereClause = groups.isEmpty() ? "FALSE" : String.join(" OR ", groups);
		return "SELECT EXISTS (SELECT * FROM {schema}.egbs_taxperiod taxperiod WHERE " + whereClause + ")";
	}

    private String getQueryForCollection(Set<String> values, List<Object> preparedStatementValues) {
        StringBuilder query = new StringBuilder();
        if (!values.isEmpty()) {
            query.append(" (").append(getPlaceholders(values.size()));
            preparedStatementValues.addAll(values);
        }
        return query.append(")").toString();
    }

    private static String getPlaceholders(int count) {
        StringBuilder placeholders = new StringBuilder("?");
        for (int i = 1; i < count; i++)
            placeholders.append(",?");
        return placeholders.toString();
    }
}
