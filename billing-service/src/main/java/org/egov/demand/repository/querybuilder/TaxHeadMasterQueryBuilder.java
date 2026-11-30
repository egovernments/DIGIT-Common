package org.egov.demand.repository.querybuilder;

import java.util.List;
import java.util.Set;

import org.egov.demand.model.TaxHeadMasterCriteria;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class TaxHeadMasterQueryBuilder {
	
	public static final String UPDATE_QUERY = "UPDATE {schema}.egbs_taxheadmaster SET  category = ?, service = ?,"
			+ " name = ?, code=?, isdebit = ?, isactualdemand = ?, orderno = ?, validfrom = ?, validtill = ?,"
			+ " lastmodifiedby = ?, lastmodifiedtime = ? WHERE tenantid = ? and id = ?";

	public static final String INSERT_QUERY = "INSERT INTO egbs_taxheadmaster(id, tenantid, category,"
			+ " service, name, code, isdebit,isactualdemand, orderno, validfrom, validtill,"
			+ " createdby, createdtime, lastmodifiedby, lastmodifiedtime)"
			+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);";

	private static final String BASE_QUERY = "SELECT *,taxhead.id AS taxheadId,"
			+ " taxhead.tenantid AS taxheadTenantid, taxhead.service taxheadService,"
			+ " taxhead.createdby AS taxcreatedby, taxhead.createdtime AS taxcreatedtime, taxhead.lAStmodifiedby AS taxlAStmodifiedby,"
			+ " taxhead.lAStmodifiedtime AS taxlAStmodifiedtime,glcode.id AS glCodeId, glcode.tenantid AS glCodeTenantId,glcode.service AS glCodeService,"
			+ " glcode.createdby AS glcreatedby, glcode.createdtime AS glcreatedtime, glcode.lastmodifiedby AS gllastmodifiedby,"
			+ " glcode.lastmodifiedtime AS gllastmodifiedtime"
			+ " FROM {schema}.egbs_taxheadmaster taxhead LEFT OUTER Join egbs_glcodemaster glcode "
			+ " ON taxhead.code=glcode.taxhead and taxhead.tenantid=glcode.tenantid "
			+ " WHERE taxhead.tenantId = ? ";
	
	public String getQuery(final TaxHeadMasterCriteria searchTaxHead, final List<Object> preparedStatementValues) {
		final StringBuilder selectQuery = new StringBuilder(BASE_QUERY);
		log.info("get query");
	    addWhereClause(selectQuery, preparedStatementValues, searchTaxHead);
		addOrderByClause(selectQuery);
		log.info("Query from taxHeadMaster querybuilde for search : " + selectQuery);
		return selectQuery.toString();
	}
	
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private void addWhereClause(final StringBuilder selectQuery, final List preparedStatementValues,
			final TaxHeadMasterCriteria searchTaxHead) {
		
		// BASE_QUERY always has a tenantId placeholder, so it is always bound
		preparedStatementValues.add(searchTaxHead.getTenantId());
		
		if(searchTaxHead.getService() != null){
			selectQuery.append(" AND taxhead.service = ?");
			preparedStatementValues.add(searchTaxHead.getService());
		}
		
		if (searchTaxHead.getName() != null) {
			selectQuery.append(" AND taxhead.name like ?");
			preparedStatementValues.add("%" + searchTaxHead.getName() + "%");
		}

		if (searchTaxHead.getId() != null && !searchTaxHead.getId().isEmpty()) {
			selectQuery.append(" AND taxhead.id IN (" + getIdQuery(searchTaxHead.getId(), preparedStatementValues));
		}else if(searchTaxHead.getCode() != null && !searchTaxHead.getCode().isEmpty()) {
			selectQuery.append(" AND taxhead.code IN ("+ getIdQuery(searchTaxHead.getCode(), preparedStatementValues));
		}
		
		if (searchTaxHead.getCategory() != null) {
			selectQuery.append(" AND taxhead.category = ?");
			preparedStatementValues.add(searchTaxHead.getCategory());
		}
		
		if (searchTaxHead.getIsActualDemand() != null) {
			selectQuery.append(" AND taxhead.isActualDemand = ?");
			preparedStatementValues.add(searchTaxHead.getIsActualDemand());
		}
		
		if (searchTaxHead.getIsDebit() != null) {
			selectQuery.append(" AND taxhead.isDebit = ?");
			preparedStatementValues.add( searchTaxHead.getIsDebit());
		}
		

	}
	
	private void addOrderByClause(final StringBuilder selectQuery) {
		
		selectQuery.append(" ORDER BY taxhead.validfrom,taxhead.code");
	}
	
	private static String getIdQuery(Set<String> idList, List<Object> preparedStatementValues) {

		StringBuilder query = new StringBuilder();
		if (!idList.isEmpty()) {
			query.append("?");
			for (int i = 1; i < idList.size(); i++)
				query.append(",?");
			preparedStatementValues.addAll(idList);
		}
		return query.append(")").toString();
	}
}
