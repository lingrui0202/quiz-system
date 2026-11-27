<template>
  <div>
    <el-alert
      v-if="loadError"
      :title="'加载失败：' + loadError"
      type="error"
      :closable="false"
      show-icon
      class="load-error">
      <div class="load-error-hint">后端没连上或服务还没起完。确认服务后在下面点「查询」重试。</div>
    </el-alert>

    <el-form :inline="true" :model="query" class="query-form" label-width="72px">
      <el-form-item label="用户名">
        <el-input
          v-model="query.username"
          placeholder="用户名关键词"
          clearable
          style="width: 150px"
          @keyup.enter.native="handleQuery"
        ></el-input>
      </el-form-item>
      <el-form-item label="邮箱">
        <el-input
          v-model="query.email"
          placeholder="邮箱关键词"
          clearable
          style="width: 180px"
          @keyup.enter.native="handleQuery"
        ></el-input>
      </el-form-item>
      <el-form-item label="角色">
        <el-select v-model="query.role" placeholder="全部角色" clearable style="width: 120px">
          <el-option label="管理员" :value="1"></el-option>
          <el-option label="普通用户" :value="0"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="注册日期">
        <el-date-picker
          v-model="query.dateRange"
          type="daterange"
          value-format="yyyy-MM-dd"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 240px"
          unlink-panels>
        </el-date-picker>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" @click="handleQuery">查询</el-button>
        <el-button icon="el-icon-refresh-left" @click="handleResetQuery">重置</el-button>
        <el-button type="success" icon="el-icon-plus" @click="openAdd">新增用户</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border stripe empty-text="还没有用户，点「新增用户」加一个">
      <el-table-column prop="id" label="ID" width="70"></el-table-column>
      <el-table-column prop="name" label="用户名" width="160"></el-table-column>
      <el-table-column prop="email" label="邮箱" min-width="190"></el-table-column>
      <el-table-column label="角色" width="110">
        <template slot-scope="scope">
          <el-tag :type="scope.row.role === 1 ? 'warning' : 'info'" size="mini">
            {{ scope.row.role === 1 ? '管理员' : '普通用户' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="密码" width="100">
        <template>
          <el-tag size="mini" type="success">已加密</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="date" label="注册日期" width="130"></el-table-column>
      <el-table-column label="操作" width="260">
        <template slot-scope="scope">
          <el-button size="mini" @click="openEdit(scope.row)">编辑</el-button>
          <el-button size="mini" type="warning" @click="handleReset(scope.row)">重置密码</el-button>
          <el-button
            type="danger"
            size="mini"
            :disabled="scope.row.id === currentUserId"
            :title="scope.row.id === currentUserId ? '不能删除当前登录的账号' : ''"
            @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      background
      @size-change="handleSizeChange"
      @current-change="handlePageChange"
      :current-page="currentPage"
      :page-sizes="[5, 10, 20]"
      :page-size="pageSize"
      layout="total, sizes, prev, pager, next"
      :total="total">
    </el-pagination>

    <el-dialog
      :title="dialogTitle"
      :visible.sync="dialogVisible"
      width="460px"
      top="8vh"
      append-to-body
      :close-on-click-modal="false">
      <el-form :model="form" :rules="rules" ref="userForm" label-width="90px">
        <el-form-item label="用户名" prop="name">
          <el-input v-model="form.name" placeholder="登录用的用户名" maxlength="32"></el-input>
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="form.id ? '留空表示不修改密码' : '至少 6 位'"></el-input>
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            :placeholder="form.id ? '修改密码时再输一遍' : '再输入一次密码'"></el-input>
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="选填"></el-input>
        </el-form-item>
        <!-- 只有管理端能选角色；用户端注册页没有这个选项 -->
        <el-form-item label="角色" prop="role">
          <el-radio-group v-model="form.role">
            <el-radio :label="0">普通用户</el-radio>
            <el-radio :label="1">管理员</el-radio>
          </el-radio-group>
          <div v-if="form.id === currentUserId" class="role-tip">当前登录账号只能保持管理员角色</div>
        </el-form-item>
      </el-form>

      <span slot="footer">
        <el-button @click="dialogVisible = false">取 消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确 定</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import { pageUsers, createUser, updateUser, removeUser, resetPassword } from '@/api/user'
import { getUser } from '@/api/auth'

function emptyForm() {
  return {
    id: null,
    name: '',
    password: '',
    confirmPassword: '',
    email: '',
    role: 0
  }
}

export default {
  name: 'UserView',
  data() {
    const checkPassword = (rule, value, callback) => {
      if (!this.form.id && !value) {
        callback(new Error('请输入密码'))
        return
      }
      if (value && (value.length < 6 || value.length > 32)) {
        callback(new Error('密码长度 6 到 32 位'))
        return
      }
      if (this.form.confirmPassword) {
        this.$refs.userForm.validateField('confirmPassword')
      }
      callback()
    }

    const checkConfirm = (rule, value, callback) => {
      if (!this.form.id && !this.form.password && !value) {
        callback(new Error('请再输入一次密码'))
        return
      }
      if (this.form.password && value !== this.form.password) {
        callback(new Error('两次输入的密码不一致'))
        return
      }
      callback()
    }

    return {
      tableData: [],
      loadError: '',
      loading: false,
      submitting: false,
      query: {
        username: '',
        email: '',
        role: '',
        dateRange: []
      },
      currentPage: 1,
      pageSize: 5,
      total: 0,
      dialogVisible: false,
      dialogTitle: '新增用户',
      form: emptyForm(),
      rules: {
        name: [
          { required: true, message: '请输入用户名', trigger: 'blur' },
          { min: 2, max: 32, message: '用户名 2 到 32 位', trigger: 'blur' }
        ],
        password: [{ validator: checkPassword, trigger: 'blur' }],
        confirmPassword: [{ validator: checkConfirm, trigger: 'blur' }],
        email: [{ type: 'email', message: '邮箱格式不对', trigger: 'blur' }]
      }
    }
  },
  computed: {
    /** 当前登录账号的 id：用来禁止把自己删掉/降级，避免管理端再也进不去 */
    currentUserId() {
      const u = getUser()
      return u ? u.id : null
    }
  },
  created() {
    this.loadPage()
  },
  methods: {
    async loadPage() {
      this.loading = true
      try {
        const range = this.query.dateRange || []
        const result = await pageUsers({
          page: this.currentPage,
          pageSize: this.pageSize,
          username: this.query.username.trim(),
          email: this.query.email.trim(),
          role: this.query.role,
          dateFrom: range[0] || '',
          dateTo: range[1] || ''
        })
        this.total = result.total

        // 删掉最后一页最后一条后页码会越界，退回一页
        if (result.list.length === 0 && this.currentPage > 1 && this.total > 0) {
          this.currentPage = Math.max(1, Math.ceil(this.total / this.pageSize))
          this.loading = false
          return this.loadPage()
        }

        this.tableData = result.list
        this.loadError = ''
      } catch (e) {
        this.loadError = e.message
        this.$message.error(e.message)
        this.tableData = []
        this.total = 0
      } finally {
        this.loading = false
      }
    },
    handleQuery() {
      this.currentPage = 1
      this.loadPage()
    },
    handleResetQuery() {
      this.query = { username: '', email: '', role: '', dateRange: [] }
      this.currentPage = 1
      this.loadPage()
    },
    handlePageChange(page) {
      this.currentPage = page
      this.loadPage()
    },
    handleSizeChange(size) {
      this.pageSize = size
      this.currentPage = 1
      this.loadPage()
    },
    openAdd() {
      this.dialogTitle = '新增用户'
      this.form = emptyForm()
      this.dialogVisible = true
      this.$nextTick(() => {
        this.$refs.userForm.clearValidate()
      })
    },
    openEdit(row) {
      this.dialogTitle = '编辑用户'
      this.form = {
        id: row.id,
        name: row.name,
        password: '',
        confirmPassword: '',
        email: row.email,
        role: row.role
      }
      this.dialogVisible = true
      this.$nextTick(() => {
        this.$refs.userForm.clearValidate()
      })
    },
    submitForm() {
      this.$refs.userForm.validate(async valid => {
        if (!valid) {
          return
        }

        // 把自己降成普通用户 = 管理端立刻进不去，先拦下
        if (this.form.id === this.currentUserId && this.form.role !== 1) {
          this.$message.warning('不能把当前登录的账号改成普通用户')
          return
        }

        this.submitting = true
        try {
          if (this.form.id) {
            await updateUser(this.form.id, this.form)
            this.$message.success('修改成功')
          } else {
            await createUser(this.form)
            this.$message.success('新增成功')
          }
          this.dialogVisible = false
          await this.loadPage()
        } catch (e) {
          this.$message.error(e.message)
        } finally {
          this.submitting = false
        }
      })
    },
    handleReset(row) {
      this.$confirm(
        '确定把「' + row.name + '」的密码重置为 123456 吗？',
        '重置密码',
        { type: 'warning' }
      ).then(async () => {
        try {
          await resetPassword(row.id)
          this.$message.success('已重置为 123456')
        } catch (e) {
          this.$message.error(e.message)
        }
      }).catch(() => {})
    },
    handleDelete(row) {
      if (row.id === this.currentUserId) {
        this.$message.warning('不能删除当前登录的账号')
        return
      }
      this.$confirm('确定删除用户「' + row.name + '」吗？', '提示', {
        type: 'warning'
      }).then(async () => {
        try {
          await removeUser(row.id)
          this.$message.success('删除成功')
          await this.loadPage()
        } catch (e) {
          this.$message.error(e.message)
        }
      }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.query-form {
  padding-top: 18px;
}

.load-error {
  margin-top: 16px;
  margin-bottom: 4px;
}

.load-error-hint {
  font-size: 12px;
  color: #909399;
  line-height: 1.8;
}

.pager {
  margin-top: 16px;
  text-align: right;
}

.role-tip {
  font-size: 12px;
  color: #e6a23c;
  line-height: 1.6;
}
</style>
