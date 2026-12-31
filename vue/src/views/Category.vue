<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.name"
            class="search-input"
            :placeholder="t('category.searchPh')"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.query') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">{{ t('common.reset') }}</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">{{ t('category.addBtn') }}</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">{{ t('common.batchDelete') }}</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px">
      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="5" />
        <template v-else>
      <el-table :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty :description="t('category.emptyText')" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column label="ID" prop="id" sortable width="80" align="center" />
        <el-table-column :label="t('category.colName')" prop="name" min-width="180" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.name }}</span>
            <span
                v-if="currentLocaleRef !== 'zh-CN' && translateCategoryName(scope.row.name, currentLocaleRef) !== scope.row.name"
                style="margin-left: 6px; font-size: 12px; color: var(--el-text-color-secondary);"
            >
              ({{ translateCategoryName(scope.row.name, currentLocaleRef) }})
            </span>
          </template>
        </el-table-column>
        <el-table-column :label="t('category.colType')" prop="type" width="128" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.type === '收入' ? 'success' : 'danger'" size="small" effect="light">
              {{ translateBillType(scope.row.type, currentLocaleRef) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" align="center" width="170" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <el-button
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                {{ t('common.edit') }}
              </el-button>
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
    <el-dialog v-model="data.formVisible" :title="t('category.dialogTitle')" width="min(calc(480px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="rules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item :label="t('category.nameLabel')" prop="name">
          <el-input v-model="data.form.name" :placeholder="t('category.namePh')" />
        </el-form-item>
        <el-form-item :label="t('category.typeLabel')" prop="type">
          <el-select style="width: 100%;" v-model="data.form.type">
            <el-option value="收入" :label="translateBillType('收入', currentLocaleRef)" />
            <el-option value="支出" :label="translateBillType('支出', currentLocaleRef)" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.formVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" @click="save">
            {{ t('common.save') }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import { Delete, Edit, Search, Refresh, Plus } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import PageSkeleton from "@/components/PageSkeleton.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";
import { request } from "@/utils/request.js";
import { getStoredLoginUser } from "@/utils/auth.js";
import { currentLocaleRef } from "@/i18n/index.js";
import { translateBillType, translateCategoryName } from "@/i18n/enums.js";

const { t } = useI18n();

const data = reactive({
  user: getStoredLoginUser(),
  form: {},
  name: null,
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  ids: []
});

const rules = computed(() => ({
  name: [
    { required: true, message: t("category.nameRequired"), trigger: "blur" }
  ],
  type: [
    { required: true, message: t("category.typeRequired"), trigger: "blur" }
  ]
}));

const formRef = ref();

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer();

const load = () => {
  const loadSeq = beginLoad();
  request.get("/categories", {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      name: data.name
    }
  }).then(res => {
    if (res.code === 200 && res.data) {
      data.tableData = res.data.list || [];
      data.total = res.data.total || 0;
    } else {
      data.tableData = [];
      data.total = 0;
      if (res.msg) ElMessage.warning(res.msg);
    }
  }).finally(() => {
    endLoad(loadSeq);
  });
};
load();

const handleSearch = () => {
  data.pageNum = 1;
  load();
};

const reset = () => {
  data.name = null;
  data.pageNum = 1;
  load();
};

const handleAdd = () => {
  data.formVisible = true;
  data.form = {};
};

const handleUpdate = (row) => {
  data.form = JSON.parse(JSON.stringify(row));
  data.formVisible = true;
};

const handleDelete = (id) => {
  ElMessageBox.confirm(t("category.delConfirm"), t("category.delTitle"), {
    confirmButtonText: t("common.confirm"),
    cancelButtonText: t("common.cancel"),
    type: "warning"
  }).then(() => {
    request.delete("/categories/" + id).then(res => {
      if (res.code === 200) {
        ElMessage.success(t("category.opSuccess"));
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

const save = () => {
  formRef.value.validate((valid) => {
    if (valid) {
      data.form.id ? update() : add();
    }
  });
};

const add = () => {
  request.post("/categories", data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false;
      ElMessage.success(t("category.opSuccess"));
      load();
    } else {
      ElMessage.error(res.msg);
    }
  });
};

const update = () => {
  request.put("/categories/" + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false;
      ElMessage.success(t("category.opSuccess"));
      load();
    } else {
      ElMessage.error(res.msg);
    }
  });
};

const delBatch = () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t("category.selectFirst"));
  } else {
    ElMessageBox.confirm(t("category.delConfirm"), t("category.delTitle"), {
      confirmButtonText: t("common.confirm"),
      cancelButtonText: t("common.cancel"),
      type: "warning"
    }).then(() => {
      request.delete("/categories/batch", { data: data.ids }).then(res => {
        if (res.code === 200) {
          ElMessage.success(t("category.opSuccess"));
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
