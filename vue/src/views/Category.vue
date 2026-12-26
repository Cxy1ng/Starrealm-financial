<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.name"
            class="search-input"
            placeholder="输入分类名以查询"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">重置</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">添加分类</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">批量删除</el-button>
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
          <el-empty description="暂无收支分类数据" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column label="ID" prop="id" sortable width="80" align="center" />
        <el-table-column label="分类名称" prop="name" min-width="160" show-overflow-tooltip/>
        <el-table-column label="收支类型" prop="type" width="120" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.type === '收入' ? 'success' : 'danger'" size="small" effect="light">
              {{ scope.row.type }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="160" fixed="right">
          <template #default="scope">
            <div class="table-action-group">
              <el-button
                  link
                  type="primary"
                  @click="handleUpdate(scope.row)"
                  :icon="Edit">
                编辑
              </el-button>
              <el-button
                  link
                  type="danger"
                  @click="handleDelete(scope.row.id)"
                  :icon="Delete"
              >
                删除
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
    <el-dialog v-model="data.formVisible" title="分类详情" width="min(calc(480px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="data.rules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="data.form.name" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="收支类型" prop="type">
          <el-select style="width: 100%;" v-model="data.form.type">
            <el-option value="收入" />
            <el-option value="支出" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="data.formVisible = false">取消</el-button>
          <el-button type="primary" @click="save">
            保存
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {reactive, ref} from "vue";
import {Delete, Edit, Search, Refresh, Plus} from "@element-plus/icons-vue";
import {ElMessage, ElMessageBox} from "element-plus";
import PageSkeleton from "@/components/PageSkeleton.vue";
import {useSkeletonBuffer} from "@/composables/useSkeletonBuffer.js";
import {request} from "@/utils/request.js";
import {getStoredLoginUser} from "@/utils/auth.js";

const data = reactive({
  user: getStoredLoginUser(),
  form: {},
  name: null,
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  formVisible: false,
  ids:[],
  rules: {
    name: [
      {required: true, message: '请输入分类名称', trigger: 'blur'},
    ],
    type: [
      {required: true, message: '请输入收支类型', trigger: 'blur'},
    ]
  }
})

const formRef = ref()

const { showSkeleton, isRefreshing, beginLoad, endLoad } = useSkeletonBuffer()

const load = () => {
  const loadSeq = beginLoad()
  request.get('/categories', {
    params: {
      pageNum: data.pageNum,
      pageSize: data.pageSize,
      name: data.name,
    }
  }).then(res => {
    if (res.code === 200 && res.data) {
      data.tableData = res.data.list || []
      data.total = res.data.total || 0
    } else {
      data.tableData = []
      data.total = 0
      if (res.msg) ElMessage.warning(res.msg)
    }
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
  data.name = null
  data.pageNum = 1
  load()
}

const handleAdd = () => {
  data.formVisible = true
  data.form = {}
}

const handleUpdate = (row) => {
  data.form = JSON.parse(JSON.stringify(row))
  data.formVisible = true
}

const handleDelete = (id) => {
  ElMessageBox.confirm('删除分类是永久且不可逆的。您确定要删除吗？','删除确认',{
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(() => {
    request.delete('/categories/' + id).then(res=>{
      if (res.code === 200) {
        ElMessage.success('操作成功')
        load()
      } else {
        ElMessage.error(res.msg)
      }
    })
  }).catch()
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
  request.post('/categories', data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false
      ElMessage.success('操作成功')
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const update = () => {
  request.put('/categories/' + data.form.id, data.form).then(res => {
    if (res.code === 200) {
      data.formVisible = false
      ElMessage.success('操作成功')
      load()
    } else {
      ElMessage.error(res.msg)
    }
  })
}

const delBatch = () => {
  if (data.ids.length === 0) {
    ElMessage.warning('请选择数据')
  } else {
    ElMessageBox.confirm('删除分类是永久且不可逆的。您确定要删除吗？','删除确认',{
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning',
    }).then(() => {
      request.delete('/categories/batch', {data: data.ids}).then(res => {
        if (res.code === 200) {
          ElMessage.success('操作成功')
          load()
        } else {
          ElMessage.error(res.msg)
        }
      })
    }).catch()
  }
}
</script>

<style scoped>

</style>
