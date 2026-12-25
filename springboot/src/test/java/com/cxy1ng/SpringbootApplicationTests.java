package com.cxy1ng;

import com.cxy1ng.entity.Bill;
import com.cxy1ng.entity.Plan;
import com.cxy1ng.entity.PlanDetail;
import com.cxy1ng.mapper.BillMapper;
import com.cxy1ng.mapper.PlanDetailMapper;
import com.cxy1ng.mapper.PlanMapper;
import com.cxy1ng.mapper.PlanMemberMapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class SpringbootApplicationTests {

	@Resource
	private PlanMapper planMapper;
	@Resource
	private PlanDetailMapper planDetailMapper;
	@Resource
	private PlanMemberMapper planMemberMapper;
	@Resource
	private BillMapper billMapper;

	@Test
	@DisplayName("Spring 上下文与核心 MyBatis 映射 SQL 真库联调校验")
	void contextLoadsAndMapperQueriesSucceed() {
		Plan planQuery = new Plan();
		planQuery.setParticipantUserId(1);
		assertNotNull(planMapper.selectAll(planQuery));

		PlanDetail detailQuery = new PlanDetail();
		detailQuery.setPlanId(3);
		detailQuery.setKeyword("test");
		assertNotNull(planDetailMapper.selectAll(detailQuery));

		assertNotNull(planMemberMapper.selectByPlanIdWithContribution(3));

		Bill billQuery = new Bill();
		billQuery.setUserId(1);
		billQuery.setExcludePlanBound(true);
		assertNotNull(billMapper.selectAll(billQuery));
	}

}
