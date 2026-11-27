<template>
  <div class="login-page">
    <div class="login-card">
      <h1>Quiz 管理端</h1>
      <p class="sub">只有管理员账号能登录</p>

      <el-form :model="form" :rules="rules" ref="loginForm" @submit.native.prevent="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" prefix-icon="el-icon-user" placeholder="用户名" autocomplete="username"></el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" prefix-icon="el-icon-lock" type="password" show-password
                    placeholder="密码" autocomplete="current-password" @keyup.enter.native="submit"></el-input>
        </el-form-item>
        <el-button type="primary" :loading="loading" class="login-btn" @click="submit">登 录</el-button>
      </el-form>

      <p class="tip" :class="tipType">{{ tip }}</p>
    </div>
  </div>
</template>

<script>
import { login, getToken, isAdmin } from '@/api/auth'

export default {
  name: 'LoginView',
  data() {
    return {
      form: { username: '', password: '' },
      loading: false,
      tip: '',
      tipType: 'error',
      rules: {
        username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      }
    }
  },
  created() {
    // 已经登录过（且是管理员）就直接进去
    if (getToken() && isAdmin()) {
      this.$router.replace('/user')
    }
  },
  methods: {
    submit() {
      this.$refs.loginForm.validate(async valid => {
        if (!valid) return

        this.loading = true
        this.tip = ''
        try {
          await login(this.form.username, this.form.password)
          this.$message.success('登录成功')
          this.$router.replace(this.$route.query.redirect || '/user')
        } catch (e) {
          this.tip = e.message
          this.tipType = 'error'
        } finally {
          this.loading = false
        }
      })
    }
  }
}
</script>

<style scoped>
.login-page {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #eef2ff 0%, #f8fafc 45%, #ecfeff 100%);
}

.login-card {
  width: 360px;
  padding: 30px 28px;
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.08);
}

h1 {
  margin: 0 0 6px;
  font-size: 22px;
}

.sub {
  margin: 0 0 20px;
  font-size: 13px;
  color: #6b7280;
}

.login-btn {
  width: 100%;
}

.tip {
  min-height: 20px;
  margin: 12px 0 0;
  font-size: 13px;
  color: #dc2626;
}
</style>
