<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.title"
            class="search-input"
            :placeholder="t('admin.notice.searchPh')"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('admin.notice.searchBtn') }}</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">{{ t('admin.notice.resetBtn') }}</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">{{ t('admin.notice.createBtn') }}</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">{{ t('admin.notice.batchDeleteBtn') }}</el-button>
      </div>
    </el-card>
    <el-card style="margin-top: 10px">
      <div class="sr-table-shell">
        <div v-if="isRefreshing && !showSkeleton" class="sr-refresh-indicator"></div>
        <PageSkeleton v-if="showSkeleton" variant="table" :rows="6" :columns="6" />
        <template v-else>
      <el-table :data="data.tableData"
                :table-layout="'auto'"
                :default-sort="{ prop: 'id', order: 'descending'}"
                @selection-change="handleSelectionChange"
                >
        <template #empty>
          <el-empty :description="t('admin.notice.emptyText')" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column :label="t('admin.notice.colId')" prop="id" sortable width="80" align="center"/>
        <el-table-column :label="t('admin.notice.colTitle')" prop="title" min-width="180" show-overflow-tooltip />
        <el-table-column :label="t('admin.notice.colContent')" prop="content" min-width="220" show-overflow-tooltip/>
        <el-table-column :label="t('admin.notice.colTime')" prop="time" width="175" show-overflow-tooltip>
          <template #default="{ row }">{{ formatTime(row.time) }}</template>
        </el-table-column>
        <el-table-column :label="t('admin.notice.colAuthor')" prop="user" width="120" show-overflow-tooltip/>
        <el-table-column :label="t('admin.notice.colActions')" width="180" align="center" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <el-button
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                {{ t('admin.notice.editBtn') }}
              </el-button>
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                {{ t('admin.notice.deleteBtn') }}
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
    <el-dialog v-model="data.formVisible" :title="t('admin.notice.dialogTitle')" width="min(calc(560px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="formRules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item :label="t('admin.notice.colTitle')" prop="title">
          <el-input v-model="data.form.title" autocomplete="off"/>
        </el-form-item>
        <el-form-item :label="t('admin.notice.colContent')" prop="content">
          <el-input v-model="data.form.content" type="textarea" :rows="5" autocomplete="off"/>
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
import {computed, reactive, ref} from "vue";
import {useI18n} from "vue-i18n";
import {Delete, Edit, Search, Refresh, Plus} from "@element-plus/icons-vue";
import PageSkeleton from "@/components/PageSkeleton.vue";
import {useSkeletonBuffer} from "@/composables/useSkeletonBuffer.js";
import {request} from "@/utils/request.js";
import {ElMessage, ElMessageBox} from 'element-plus'
import { getStoredLoginUser } from "@/utils/auth.js";
import { localePrefsRef } from "@/i18n/index.js";
import { formatLocalizedDate } from "@/utils/localePrefs.js";

const { t } = useI18n();

const data = reactive({
  user: getStoredLoginUser(),
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  title: null,
  formVisible: false,
  ids:[],
})

const formRules = computed(() => ({
  title: [
    {required: true, message: t('admin.notice.ruleTitleRequired'), trigger: 'blur'},
  ],
  content: [
    {required: true, message: t('admin.notice.ruleContentRequired'), trigger: 'blur'},
  ]
}))

const formatTime = (tVal) => (tVal ? formatLocalizedDate(tVal, { ...localePrefsRef.value, withTime: true }) : '-')

const formRef = ref()

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()

const load = () => {
  const loadSeq = beginLoad()
  request.get('/notices', {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      title: data.title,
    }
  }).then(res => {
    data.tableData = res.data.list
    data.total = res.data.total
  }).finally(() => {
    endLoad(loadSeq)
  })
}
load()

const handleSearch = () => {
  data.pageNum = 1
  load()
}

const reset = () => {
  data.title = null
  data.pageNum = 1
  load()
}

const handleAdd = () => {
  data.form = {}
  data.formVisible = true
}

const handleUpdate = (row) => {
  data.form = JSON.parse(JSON.stringify(row))
  data.formVisible = true
}

const handleDelete = (id) => {
  ElMessageBox.confirm(t('admin.notice.delConfirmMsg'), t('admin.notice.delConfirmTitle'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    type: 'warning',
  }).then(() => {
    request.delete('/notices/' + id).then(res=>{
      if (res.code === 200) {
        ElMessage.success(t('admin.notice.opSuccess'))
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
  }).catch(() => {})
}

const handleSelectionChange = (rows) => {
  data.ids = rows.map(row => row.id)
}

const save = () => {
  formRef.value.validate((valid) => {
    if (valid) {
      data.form.id ? update() : add()
    }
  })
}

const add = () => {
  request.post('/notices', data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.notice.opSuccess'))
      data.formVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const update = () => {
  request.put('/notices/' + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success(t('admin.notice.opSuccess'))
      data.formVisible = false
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const delBatch = () => {
  if (data.ids.length === 0) {
    ElMessage.warning(t('admin.notice.selectFirstWarn'))
  } else {
    ElMessageBox.confirm(t('admin.notice.delConfirmMsg'), t('admin.notice.delConfirmTitle'), {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    }).then(() => {
      request.delete('/notices/batch', {data: data.ids}).then(res => {
        if (res.code === 200) {
          ElMessage.success(t('admin.notice.opSuccess'))
          load()
        } else {
          ElMessage.error(res.msg)
        }
      })
    }).catch(() => {})
  }
}
</script>

<style scoped>

</style>
