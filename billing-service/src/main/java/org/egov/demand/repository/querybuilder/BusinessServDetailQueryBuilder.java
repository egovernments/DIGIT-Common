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

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.egov.demand.model.BusinessServiceDetail;
import org.egov.demand.web.contract.BusinessServiceDetailCriteria;
import org.egov.tracer.model.CustomException;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@Slf4j
public class BusinessServDetailQueryBuilder {

    private static final String BASE_QUERY = "SELECT * FROM {schema}.EGBS_BUSINESS_SERVICE_DETAILS businessservice ";

    public String prepareSearchQuery(final BusinessServiceDetailCriteria businessServiceDetailCriteria, final List<Object> preparedStatementValues) {
        final StringBuilder selectQuery = new StringBuilder(BASE_QUERY);
        log.debug("prepareSearchQuery --> ");
        prepareWhereClause(selectQuery, preparedStatementValues, businessServiceDetailCriteria);
        log.debug("Search business service details query from BusinessServDetailQueryBuilder -> " + selectQuery);
        return selectQuery.toString();
    }

    private void prepareWhereClause(final StringBuilder selectQuery, final List<Object> preparedStatementValues,
                                    final BusinessServiceDetailCriteria businessServiceDetailCriteria) {

        // Searches are always scoped to one tenant; a blank tenantId must not widen the search to all tenants
        if (StringUtils.isBlank(businessServiceDetailCriteria.getTenantId()))
            throw new CustomException("EG_BS_TENANTID_REQUIRED", "tenantId is mandatory for business service search");

        List<String> conditions = new ArrayList<>();
        conditions.add("businessservice.tenantId = ?");
        preparedStatementValues.add(businessServiceDetailCriteria.getTenantId());

        if (!CollectionUtils.isEmpty(businessServiceDetailCriteria.getBusinessService()))
            conditions.add("businessservice.businessservice IN " +
                    getQueryForCollection(businessServiceDetailCriteria.getBusinessService(), preparedStatementValues));

        if (!CollectionUtils.isEmpty(businessServiceDetailCriteria.getId()))
            conditions.add("businessservice.id IN " +
                    getQueryForCollection(businessServiceDetailCriteria.getId(), preparedStatementValues));

        selectQuery.append(" WHERE ").append(String.join(" AND ", conditions));
    }

    /**
     * Builds an EXISTS query that checks whether any of the given business service
     * details clash with an existing row. The values are added to
     * preparedStatementValues in the order of the placeholders.
     */
    public String prepareQueryForValidation(List<BusinessServiceDetail> businessServiceDetailList, String mode,
                                            final List<Object> preparedStatementValues) {
        List<String> groups = new ArrayList<>();
        for (BusinessServiceDetail businessServiceDetail : businessServiceDetailList) {
            List<String> conditions = new ArrayList<>();
            if (StringUtils.isNotBlank(businessServiceDetail.getBusinessService())) {
                conditions.add("businessservice.businessservice = ?");
                preparedStatementValues.add(businessServiceDetail.getBusinessService());
            }
            if ("edit".equalsIgnoreCase(mode)) {
                conditions.add("businessservice.id != ?");
                preparedStatementValues.add(String.valueOf(businessServiceDetail.getId()));
            }
            if (StringUtils.isNotBlank(businessServiceDetail.getTenantId())) {
                conditions.add("businessservice.tenantId = ?");
                preparedStatementValues.add(businessServiceDetail.getTenantId());
            }
            if (!conditions.isEmpty())
                groups.add("(" + String.join(" AND ", conditions) + ")");
        }
        String whereClause = groups.isEmpty() ? "FALSE" : String.join(" OR ", groups);
        return "SELECT EXISTS (SELECT * FROM {schema}.EGBS_BUSINESS_SERVICE_DETAILS businessservice WHERE "
                + whereClause + ")";
    }

    public String getInsertQuery() {
        return "INSERT INTO {schema}.EGBS_BUSINESS_SERVICE_DETAILS(id,businessservice,collectionModesNotAllowed,partPaymentAllowed,callBackForApportioning," +
                "callBackApportionURL,createddate,lastmodifieddate,createdby,lastmodifiedby,tenantid) " +
                "values (?,?,?,?,?,?,?,?,?,?,?);";
    }

    public String getUpdateQuery() {
        return "UPDATE {schema}.EGBS_BUSINESS_SERVICE_DETAILS SET businessservice = ?, collectionModesNotAllowed = ?, partPaymentAllowed = ?, " +
                "callBackForApportioning = ?, callBackApportionURL = ?, lastmodifieddate = ?, lastmodifiedby = ? " +
                "WHERE tenantid = ? and id = ?;";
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
