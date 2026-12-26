<template>
  <div>
    <el-card>
      <div class="table-search-row">
        <el-input
            v-model="data.title"
            class="search-input"
            placeholder="输入公告标题以查询"
            clearable
            :prefix-icon="Search"
            @keydown.enter.prevent="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button class="btn-toolbar-reset" :icon="Refresh" @click="reset">重置</el-button>
        <el-button type="success" :icon="Plus" @click="handleAdd">新建公告</el-button>
        <el-button type="danger" :icon="Delete" :disabled="!data.ids.length" @click="delBatch">批量删除</el-button>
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
          <el-empty description="暂无系统公告数据" :image-size="68" />
        </template>
        <el-table-column type="selection" width="55" align="center"/>
        <el-table-column label="ID" prop="id" sortable width="80" align="center"/>
        <el-table-column label="公告标题" prop="title" min-width="180" show-overflow-tooltip />
        <el-table-column label="内容" prop="content" min-width="220" show-overflow-tooltip/>
        <el-table-column label="发布时间" prop="time" width="165" show-overflow-tooltip/>
        <el-table-column label="发布者" prop="user" width="120" show-overflow-tooltip/>
        <el-table-column label="操作" width="160" align="center" fixed="right">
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
    <el-dialog v-model="data.formVisible" title="公告信息" width="min(calc(560px * var(--app-font-scale, 1)), 92vw)" :close-on-click-modal="false" append-to-body destroy-on-close>
      <el-form ref="formRef" :rules="data.rules" :model="data.form" style="padding: 10px 24px 0 16px;" label-position="right" label-width="auto">
        <el-form-item label="公告标题" prop="title">
          <el-input v-model="data.form.title" autocomplete="off"/>
        </el-form-item>
        <el-form-item label="内容" prop="content">
          <el-input v-model="data.form.content" type="textarea" :rows="5" autocomplete="off"/>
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
import PageSkeleton from "@/components/PageSkeleton.vue";
import {useSkeletonBuffer} from "@/composables/useSkeletonBuffer.js";
import {request} from "@/utils/request.js";
import {ElMessage, ElMessageBox} from 'element-plus'
import { getStoredLoginUser } from "@/utils/auth.js";

const data = reactive({
  user: getStoredLoginUser(),
  tableData: [],
  pageNum: 1,
  pageSize: 10,
  total: 0,
  title: null,
  formVisible: false,
  ids:[],
  rules: {
    title: [
      {required: true, message: '请输入公告标题', trigger: 'blur'},
    ],
    content: [
      {required: true, message: '请输入公告内容', trigger: 'blur'},
    ]
  }
})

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
  ElMessageBox.confirm('删除公告是永久且不可逆的。您确定要删除吗？','删除确认',{
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(() => {
    request.delete('/notices/' + id).then(res=>{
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
  request.post('/notices', data.form).then(res => {
    if (res.code === 200) {
      ElMessage.success('操作成功')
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
      ElMessage.success('操作成功')
      data.formVisible = false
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
    ElMessageBox.confirm('删除公告是永久且不可逆的。您确定要删除吗？','删除确认',{
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning',
    }).then(() => {
      request.delete('/notices/batch', {data: data.ids}).then(res => {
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
