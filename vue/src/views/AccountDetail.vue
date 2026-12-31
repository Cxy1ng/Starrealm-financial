<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.userName"
            class="search-input"
            :placeholder="t('accountDetail.searchPh')"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.query') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">{{ t('common.reset') }}</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">{{ t('common.batchDelete') }}</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px">
      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="7" />
        <template v-else>
      <el-table :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty :description="t('accountDetail.emptyText')" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column label="ID" prop="id" sortable width="80" align="center" />
        <el-table-column :label="t('accountDetail.colUserId')" prop="userId" width="95" align="center" />
        <el-table-column :label="t('accountDetail.colUserName')" prop="userName" min-width="120" show-overflow-tooltip/>
        <el-table-column :label="t('accountDetail.colBalance')" prop="balance" min-width="135" align="right">
          <template #default="scope">
            <span class="num-font">{{ formatAccountMoney(scope.row.balance) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('accountDetail.colIncome')" prop="income" min-width="130" align="right">
          <template #default="scope">
            <span class="num-font" style="color: #10b981;">{{ formatAccountMoney(scope.row.income) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('accountDetail.colPay')" prop="pay" min-width="130" align="right">
          <template #default="scope">
            <span class="num-font" style="color: #ef4444;">{{ formatAccountMoney(scope.row.pay) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" align="center" width="120" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                {{ t('common.delete') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 15px">
        <el-pagination
            @current-change="load"
            @size-change="load"
            v-model:current-page="data.pageNum"
            v-model:page-size="data.pageSize"
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="data.total"
        />
      </div>
        </template>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive } from "vue";
import { useI18n } from "vue-i18n";
import { Delete, Search, Refresh } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";
import { request } from "@/utils/request.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { localePrefsRef } from "@/i18n/index.js";
import { formatCurrencyAmount } from "@/utils/localePrefs.js";

const { t } = useI18n();

const data = reactive({
  user: getStoredLoginUser(),
  userName: null,
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  ids: [],
  rules: {}
});

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer();

const load = () => {
  const loadSeq = beginLoad();
  request.get("/acfun", {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      userName: data.userName
    }
  }).then(res => {
    data.tableData = res.data.list;
    data.total = res.data.total;
  }).finally(() => {
    endLoad(loadSeq);
  });
};
load();

const formatAccountMoney = (val) => formatCurrencyAmount(val ?? 0, localePrefsRef.value);

const handleSearch = () => {
  data.pageNum = 1;
  load();
};

const reset = () => {
  data.userName = null;
  data.pageNum = 1;
  load();
};

const handleDelete = (id) => {
  ElMessageBox.confirm(t("accountDetail.delConfirm"), t("accountDetail.delTitle"), {
    confirmButtonText: t("common.confirm"),
    cancelButtonText: t("common.cancel"),
    type: "warning"
  }).then(() => {
    request.delete("/acfun/" + id).then(res => {
      if (res.code === 200) {
        ElMessage.success(t("accountDetail.opSuccess"));
        load();
      } else {
        ElMessage.error(res.msg);
      }
    });
  }).catch(() => {});
};

const handleSelectionChange = (rows) => {
  data.ids = rows.map(row => row.id);
};

const delBatch = () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t("accountDetail.selectFirst"));
  } else {
    ElMessageBox.confirm(t("accountDetail.delConfirm"), t("accountDetail.delTitle"), {
      confirmButtonText: t("common.confirm"),
      cancelButtonText: t("common.cancel"),
      type: "warning"
    }).then(() => {
      request.delete("/acfun/batch", { data: data.ids }).then(res => {
        if (res.code === 200) {
          ElMessage.success(t("accountDetail.opSuccess"));
          load();
        } else {
          ElMessage.error(res.msg);
        }
      });
    }).catch(() => {});
  }
};
</script>

<style scoped>

</style>
