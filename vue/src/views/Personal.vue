<template>
  <div class="personal-bento-page">
    <!-- ================= 顶部云母个人名片 Hero 横幅 ================= -->
    <div class="profile-hero-card stagger-1">
      <div class="hero-ambient-glow"></div>
      <div class="hero-main-row">
        <div class="avatar-column">
          <el-upload
              class="hero-avatar-uploader"
              :action="uploadActionUrl"
              :headers="{ token: data.user.token }"
              :show-file-list="false"
              :on-success="handleQuickAvatarSuccess"
          >
            <div class="avatar-ring-wrap" :class="{ 'ring-super-admin': data.user.perm === 15, 'ring-admin': data.user.perm >= 10 && data.user.perm < 15, 'ring-user': !data.user.perm || data.user.perm < 10 }" title="点击直接更换头像">
              <el-avatar
                  :size="92"
                  :src="data.form.avatar || data.user.avatar || defaultAvatar"
                  class="hero-avatar-img"
              />
              <div class="avatar-hover-mask">
                <el-icon :size="20"><Camera /></el-icon>
                <span>更换</span>
              </div>
            </div>
          </el-upload>
        </div>

        <div class="identity-column">
          <div class="name-badge-row">
            <h2 class="display-name" :class="{ 'name-super-admin': data.user.perm === 15, 'name-admin': data.user.perm >= 10 && data.user.perm < 15 }">{{ data.form.nickname || data.form.username || data.user.username }}</h2>
            <span class="role-pill" :class="{ 'pill-super-admin': data.user.perm === 15, 'pill-admin': data.user.perm >= 10 && data.user.perm < 15, 'pill-user': !data.user.perm || data.user.perm < 10 }">{{ roleLabel }}</span>
            <span class="security-pill" :class="{ 'is-ready': hasStoredKey }">
              <span class="dot"></span>
              {{ hasStoredKey ? 'AI 密钥已加密就绪' : 'AI 密钥待配置' }}
            </span>
          </div>
          <p class="bio-line" v-if="data.user.role === 'USER'">
            {{ data.form.descriptiontext || '保持热爱，理性记账，让每一笔收支都有迹可循。' }}
          </p>
          <p class="bio-line" v-else>
            系统管理与平台审计权限已激活，您可管理全站公共资源与数据审核。
          </p>
        </div>

        <div class="hero-cta-column">
          <el-button type="primary" class="hero-btn" @click="openEditDialog">
            <el-icon style="margin-right: 6px"><EditPen /></el-icon>编辑个人资料
          </el-button>
          <el-button class="hero-btn secondary-btn" @click="openPwdDialog">
            <el-icon style="margin-right: 6px"><Lock /></el-icon>修改登录密码
          </el-button>
        </div>
      </div>
    </div>

    <!-- ================= 下方双栏 Bento 网格：左栏账户档案卡片 + 右栏安全中心与 AI 密钥金库 ================= -->
    <el-row :gutter="20" class="bento-grid-row stagger-2">
      <!-- 左栏：基本资料详情磁贴 -->
      <el-col :xs="24" :lg="14">
        <div class="bento-panel profile-detail-panel">
          <div class="panel-head">
            <div class="panel-title-group">
              <div class="panel-icon-box">
                <el-icon :size="18"><Postcard /></el-icon>
              </div>
              <div>
                <h3 class="panel-title">账户基本资料</h3>
                <span class="panel-sub">您的个人身份信息与联系方式档案</span>
              </div>
            </div>
            <el-button type="primary" link @click="openEditDialog">
              <el-icon style="margin-right: 4px"><EditPen /></el-icon>修改资料
            </el-button>
          </div>

          <div class="info-tiles-grid">
            <div class="info-tile">
              <div class="tile-icon"><el-icon><User /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">登录用户名</span>
                <span class="tile-value num-font">{{ data.form.username || data.user.username || '-' }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Avatar /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">显示昵称</span>
                <span class="tile-value">{{ data.form.nickname || '-' }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Iphone /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">绑定手机</span>
                <span class="tile-value num-font">{{ maskPhone(data.form.phone) }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Message /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">电子邮箱</span>
                <span class="tile-value num-font">{{ maskEmail(data.form.email) }}</span>
              </div>
            </div>

            <template v-if="data.user.role === 'USER'">
              <div class="info-tile">
                <div class="tile-icon">
                  <el-icon><Female v-if="data.form.sex === '女'" /><Male v-else /></el-icon>
                </div>
                <div class="tile-body">
                  <span class="tile-label">性别</span>
                  <span class="tile-value">{{ data.form.sex || '未设置' }}</span>
                </div>
              </div>

              <div class="info-tile">
                <div class="tile-icon"><el-icon><Calendar /></el-icon></div>
                <div class="tile-body">
                  <span class="tile-label">出生日期</span>
                  <span class="tile-value num-font">{{ data.form.birth || '未设置' }}</span>
                </div>
              </div>

              <!-- 设置了出生日期的用户专属星座小卡片 -->
              <div v-if="zodiacInfo" class="info-tile zodiac-tile">
                <div class="tile-icon zodiac-icon">{{ zodiacInfo.symbol }}</div>
                <div class="tile-body">
                  <span class="tile-label">专属星座 · {{ zodiacInfo.element }}</span>
                  <span class="tile-value">{{ zodiacInfo.name }} ({{ zodiacInfo.range }})</span>
                </div>
              </div>
            </template>
          </div>

          <div v-if="data.user.role === 'USER'" class="bio-showcase-box">
            <div class="bio-box-label">
              <el-icon style="margin-right: 5px; vertical-align: -2px;"><Document /></el-icon>
              个人简介 / 理财格言
            </div>
            <div class="bio-box-content">
              {{ data.form.descriptiontext || '暂未填写个人简介，点击右上角「修改资料」记录您的理财目标吧。' }}
            </div>
          </div>
          <div v-else class="bio-showcase-box">
            <div class="bio-box-label">
              <el-icon style="margin-right: 5px; vertical-align: -2px;"><Document /></el-icon>
              管理员权限说明
            </div>
            <div class="bio-box-content">
              当前账号具备系统管理与全站数据审计权限，可统一调度公共配置、媒体资源及违规处置。
            </div>
          </div>
        </div>
      </el-col>

      <!-- 右栏：安全中心 & DeepSeek 密钥加密金库 -->
      <el-col :xs="24" :lg="10">
        <div class="right-security-stack">
          <!-- 卡片 1：AI 模型与 API 配置（密钥独立加密存储，不展示明文） -->
          <div class="bento-panel vault-panel">
            <div class="panel-head">
              <div class="panel-title-group">
                <div class="panel-icon-box vault-icon">
                  <el-icon :size="18"><Key /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">AI 模型与 API 配置</h3>
                  <span class="panel-sub">密钥加密存储，支持自定义端点、模型拉取与思考强度</span>
                </div>
              </div>
              <el-tag :type="hasStoredKey ? 'success' : 'warning'" effect="light" round>
                {{ hasStoredKey ? '已加密存储' : '未配置密钥' }}
              </el-tag>
            </div>

            <div class="vault-status-banner" :class="{ 'is-active': hasStoredKey }">
              <div class="vault-shield-icon">
                <el-icon :size="26"><CircleCheckFilled v-if="hasStoredKey" /><WarningFilled v-else /></el-icon>
              </div>
              <div class="vault-status-text">
                <div class="vault-main-line">
                  {{ hasStoredKey ? '已配置个人 API Key' : '未配置个人 API Key' }}
                </div>
                <div class="vault-sub-line">
                  {{ hasStoredKey ? '可更新密钥，或调整下方端点、模型与思考强度后保存。' : '配置密钥后即可使用智能账单分析与侧边栏 AI 助手。' }}
                </div>
              </div>
            </div>

            <!-- API Key 获取引导 -->
            <div class="vault-guide-box">
              <div class="guide-box-content">
                <el-icon class="guide-lead-icon"><Promotion /></el-icon>
                <div class="guide-text">
                  <span>未获取 API Key？可前往</span>
                  <a
                    href="https://platform.deepseek.com/"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="deepseek-portal-link"
                  >
                    DeepSeek 开放平台官网
                    <el-icon :size="12" style="margin-left: 2px;"><TopRight /></el-icon>
                  </a>
                  <span>注册并创建密钥，或在下方填写自定义兼容端点。</span>
                </div>
              </div>
            </div>

            <div class="vault-input-area ai-config-stack">
              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>API 密钥</span>
                  <span class="ai-field-hint">加密存储</span>
                </div>
                <el-input
                    v-model="newApiKeyInput"
                    type="password"
                    show-password
                    clearable
                    autocomplete="new-password"
                    :placeholder="hasStoredKey ? '输入新 API Key 覆盖已存密钥（留空则保持不变）' : '请输入 API Key (sk-...)'"
                />
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>API 端点 (Base URL，可选)</span>
                  <span class="ai-field-hint">默认：{{ aiPrefs.defaultBaseUrl }}</span>
                </div>
                <el-input
                    v-model="aiPrefs.baseUrl"
                    clearable
                    :placeholder="aiBaseUrlPlaceholder"
                />
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>当前激活模型</span>
                  <span class="ai-field-hint">支持从端点拉取或手动输入</span>
                </div>
                <div class="ai-fetch-row">
                  <el-select
                      v-model="aiPrefs.modelId"
                      filterable
                      allow-create
                      default-first-option
                      placeholder="选择或输入模型 ID"
                      class="ai-model-select"
                  >
                    <template #prefix>
                      <AiModelLogo :brand="selectedModelDisplay.brandKey" :model-id="aiPrefs.modelId" :size="16" />
                    </template>
                    <el-option
                        v-for="item in modelOptions"
                        :key="item.id"
                        :label="item.dashedLabel"
                        :value="item.id"
                    >
                      <div class="ai-model-option-item">
                        <span class="ai-option-display">
                          <AiModelLogo :brand="item.brandKey" :model-id="item.id" :size="15" />
                          <span>{{ item.dashedLabel }}</span>
                        </span>
                        <span class="ai-option-raw num-font">{{ item.id }}</span>
                      </div>
                    </el-option>
                  </el-select>
                  <el-button
                      plain
                      class="ai-fetch-btn"
                      :loading="fetchingModels"
                      @click="fetchAvailableModels"
                  >
                    <el-icon v-if="!fetchingModels" style="margin-right: 4px"><AiRefreshIcon /></el-icon>
                    获取模型
                  </el-button>
                </div>
                <div v-if="modelsFetchError" class="ai-fetch-error">{{ modelsFetchError }}</div>
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>思考强度</span>
                  <span class="ai-field-hint">可在对话输入框临时切换</span>
                </div>
                <div class="ai-effort-pills" role="radiogroup" aria-label="思考强度">
                  <button
                      v-for="opt in REASONING_EFFORT_OPTIONS"
                      :key="opt.value"
                      type="button"
                      class="ai-effort-pill"
                      :class="{ 'is-active': aiPrefs.reasoningEffort === opt.value }"
                      :title="opt.desc"
                      @click="aiPrefs.reasoningEffort = opt.value"
                  >
                    <span>{{ opt.label }}</span>
                  </button>
                </div>
              </div>

              <div class="vault-btn-row">
                <el-button
                    v-if="hasStoredKey"
                    type="danger"
                    plain
                    class="vault-action-btn vault-clear-btn"
                    :loading="savingKey || savingAiConfig"
                    @click="clearStoredApiKey"
                >
                  <el-icon style="margin-right: 5px"><Delete /></el-icon>清除已存密钥
                </el-button>
                <el-button
                    type="primary"
                    class="vault-action-btn vault-save-btn"
                    :loading="savingAiConfig"
                    @click="saveAiConfiguration"
                >
                  <el-icon style="margin-right: 5px"><Check /></el-icon>
                  {{ newApiKeyInput.trim() ? '保存密钥与配置' : '保存模型配置' }}
                </el-button>
              </div>
            </div>
          </div>

          <!-- 卡片 2：网站字体大小设置 -->
          <div class="bento-panel security-card">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box" style="background: rgba(16, 185, 129, 0.12); color: #10b981;">
                  <el-icon :size="18"><ZoomIn /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">网站字体大小设置</h3>
                  <span class="panel-sub">实时调整全站界面文字与控件尺寸，所选字号即时预览生效</span>
                </div>
              </div>
              <el-select
                  v-model="currentFontSize"
                  style="width: calc(168px * var(--app-font-scale, 1)); flex-shrink: 0;"
                  :style="{ fontSize: currentFontSize }"
                  @change="handleFontSizeChange"
              >
                <el-option
                    v-for="opt in fontSizePresets"
                    :key="opt.key"
                    :label="opt.label"
                    :value="opt.key"
                    :style="{ fontSize: opt.size, height: 'auto', lineHeight: '2.1', padding: '4px 16px' }"
                >
                  <span :style="{ fontSize: opt.size, fontWeight: currentFontSize === opt.key ? 700 : 500 }">
                    {{ opt.label }}
                  </span>
                </el-option>
              </el-select>
            </div>
          </div>

          <!-- 卡片 3：账户密码与登录安全（点击直接弹出修改密码弹窗） -->
          <div class="bento-panel security-card">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box lock-icon">
                  <el-icon :size="18"><Lock /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">登录密码与凭据安全</h3>
                  <span class="panel-sub">定期更新高强度密码可有效保护您的账务隐私</span>
                </div>
              </div>
              <el-button type="primary" plain @click="openPwdDialog">
                修改密码
              </el-button>
            </div>
          </div>

          <!-- 卡片 4：账户注销危险区域（仅普通用户可申请，进入 7 天注销冷静期） -->
          <div class="bento-panel security-card danger-zone-card" v-if="data.user.role === 'USER'">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box danger-icon-box">
                  <el-icon :size="18"><DeleteFilled /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title danger-title">账户注销</h3>
                  <span class="panel-sub">提交后进入 7 天注销冷静期；期间重新登录可自动取消注销，逾期后永久清除全部数据与文件</span>
                </div>
              </div>
              <el-button
                  type="danger"
                  :plain="deleteClickCount === 0"
                  class="danger-action-btn"
                  @click="handleDeleteAccountClick"
              >
                <el-icon style="margin-right: 4px"><Warning /></el-icon>
                {{ deleteClickCount === 0 ? '注销账户' : '再次点击确认注销' }}
              </el-button>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- ================= 近期登录设备与会话信任管理 ================= -->
    <div class="bento-panel sessions-panel stagger-3">
      <div class="panel-head sessions-head">
        <div class="panel-title-group">
          <div class="panel-icon-box sessions-icon-box">
            <el-icon :size="18"><Monitor /></el-icon>
          </div>
          <div>
            <h3 class="panel-title">登录设备与会话安全</h3>
            <span class="panel-sub">展示当前在线及近 30 天内已退出、过期或被撤销的登录记录</span>
          </div>
        </div>
        <div class="sessions-head-actions">
          <el-tag type="success" effect="light" round>
            在线 {{ activeSessionCount }} 台
          </el-tag>
          <el-button plain size="small" :loading="loadingSessions" @click="loadLoginSessions">
            <el-icon v-if="!loadingSessions" style="margin-right: 4px"><AiRefreshIcon /></el-icon>刷新
          </el-button>
          <el-button
              type="danger"
              plain
              size="small"
              :disabled="otherActiveSessionCount === 0"
              :loading="revokingOthers"
              @click="revokeAllOtherSessions"
          >
            下线其他全部设备
          </el-button>
        </div>
      </div>

      <el-table
          :data="loginSessions"
          v-loading="loadingSessions"
          :table-layout="'auto'"
          style="width: 100%"
          border
          empty-text="近 30 天内暂无登录设备记录"
      >
        <el-table-column label="设备与浏览器" min-width="200">
          <template #default="{ row }">
            <div class="session-device-cell">
              <span class="session-device-name">{{ row.deviceName || '未知设备' }}</span>
              <el-tag v-if="row.current" size="small" type="primary" effect="plain">本机</el-tag>
              <el-tag size="small" type="info" effect="plain">
                {{ row.rememberMe === 1 ? '7天免登录' : '普通会话' }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="登录 IP" prop="clientIp" min-width="130">
          <template #default="{ row }">
            <span class="num-font">{{ row.clientIp || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="登录时间" min-width="165">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.loginTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最近活跃" min-width="165">
          <template #default="{ row }">
            <span class="num-font">{{ formatSessionTime(row.lastActiveTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="115" align="center">
          <template #default="{ row }">
            <el-tooltip
                v-if="row.status === 'REVOKED' && row.revokeReason"
                :content="row.revokeReason"
                placement="top"
            >
              <el-tag
                  :type="getSessionStatusMeta(row).tagType"
                  :effect="getSessionStatusMeta(row).effect"
                  size="small"
              >
                {{ getSessionStatusMeta(row).label }}
              </el-tag>
            </el-tooltip>
            <el-tag
                v-else
                :type="getSessionStatusMeta(row).tagType"
                :effect="getSessionStatusMeta(row).effect"
                size="small"
            >
              {{ getSessionStatusMeta(row).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
                v-if="row.status === 'ACTIVE' && !row.current"
                link
                type="danger"
                size="small"
                :loading="revokingSessionId === row.id"
                @click="revokeSingleSession(row)"
            >
              撤销信任
            </el-button>
            <span v-else-if="row.current" class="session-muted-note">当前设备</span>
            <span v-else class="session-muted-note num-font">{{ formatSessionTime(row.revokeTime) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- ================= 弹窗 1：编辑个人基本资料 ================= -->
    <el-dialog
        v-model="data.formVisible"
        title="编辑个人档案资料"
        width="min(calc(520px * var(--app-font-scale, 1)), 92vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <el-form
          ref="formRef"
          :rules="data.rules"
          :model="editForm"
          style="padding: 8px 16px 0 12px;"
          label-position="right"
          label-width="96px"
      >
        <el-upload
            class="avatar-uploader"
            :action="uploadActionUrl"
            :headers="{ token: data.user.token }"
            :show-file-list="false"
            :on-success="handleDialogAvatarSuccess"
        >
          <img v-if="editForm.avatar" :src="editForm.avatar" class="avatar" />
          <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
        </el-upload>
        <el-form-item label="用户名" prop="username">
          <el-input v-model="editForm.username" disabled />
        </el-form-item>
        <el-form-item label="显示昵称" prop="nickname">
          <el-input v-model="editForm.nickname" placeholder="请输入您的昵称" clearable />
        </el-form-item>
        <el-form-item label="手机号码" prop="phone">
          <el-input v-model="editForm.phone" placeholder="请输入手机号" clearable />
        </el-form-item>
        <el-form-item label="电子邮箱" prop="email">
          <el-input v-model="editForm.email" placeholder="请输入邮箱地址" clearable />
        </el-form-item>
        <template v-if="data.user.role === 'USER'">
          <el-form-item label="性别" prop="sex">
            <el-radio-group v-model="editForm.sex">
              <el-radio value="男">
                <el-icon style="padding-right: 4px"><Male /></el-icon>男
              </el-radio>
              <el-radio value="女">
                <el-icon style="padding-right: 4px"><Female /></el-icon>女
              </el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="出生日期" prop="birth">
            <el-date-picker
                style="width: 100%"
                v-model="editForm.birth"
                type="date"
                placeholder="请选择出生日期"
                format="YYYY/MM/DD"
                value-format="YYYY-MM-DD"
                clearable
            />
          </el-form-item>
          <el-form-item label="个人简介" prop="descriptiontext">
            <el-input
                v-model="editForm.descriptiontext"
                placeholder="写一句理财格言或个人简介吧"
                type="textarea"
                :autosize="{ minRows: 2, maxRows: 4 }"
                maxlength="200"
                show-word-limit
            />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="data.formVisible = false">取消</el-button>
        <el-button type="primary" @click="updateUserProfile">保存资料</el-button>
      </template>
    </el-dialog>

    <!-- ================= 弹窗 2：修改登录密码（整合在个人中心内部，无需独立子页面） ================= -->
    <el-dialog
        v-model="pwdDialogVisible"
        title="修改账户登录密码"
        width="min(calc(460px * var(--app-font-scale, 1)), 92vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <div class="pwd-dialog-tip">
        <el-icon><Lock /></el-icon>
        <span>修改密码成功后，当前登录会话将失效并跳转至重新登录。</span>
      </div>
      <el-form
          ref="pwdFormRef"
          :model="pwdForm"
          :rules="pwdRules"
          label-position="top"
          style="padding: 4px 8px 0 8px"
      >
        <el-form-item label="当前旧密码" prop="pwd">
          <el-input
              v-model="pwdForm.pwd"
              type="password"
              show-password
              placeholder="请输入当前使用的旧密码"
              autocomplete="current-password"
          />
        </el-form-item>
        <el-form-item label="设置新密码" prop="newPwd">
          <el-input
              v-model="pwdForm.newPwd"
              type="password"
              show-password
              placeholder="请输入新密码"
              autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPwd">
          <el-input
              v-model="pwdForm.confirmPwd"
              type="password"
              show-password
              placeholder="请再次输入新密码"
              autocomplete="new-password"
              @keydown.enter.prevent="submitPwdChange"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submittingPwd" @click="submitPwdChange">
          确认修改密码
        </el-button>
      </template>
    </el-dialog>

    <!-- ================= 弹窗 3：注销账户安全验证弹窗 ================= -->
    <el-dialog
        v-model="deleteAccountDialogVisible"
        title="安全确认 · 注销账户"
        width="min(calc(440px * var(--app-font-scale, 1)), 92vw)"
        align-center
        append-to-body
        destroy-on-close
    >
      <div style="margin-bottom: 14px;">
        <el-alert
            title="提交注销后账号立即进入 7 天冷静期（当前登录凭证失效）；7 天内重新登录将自动取消注销并恢复正常使用，满 7 天未登录将被定时任务永久清除。"
            type="warning"
            :closable="false"
            show-icon
        />
      </div>
      <el-form label-position="top">
        <el-form-item label="请输入当前登录密码进行验证">
          <el-input
              v-model="deleteAccountPwd"
              type="password"
              placeholder="请输入当前密码以确认注销"
              show-password
              autocomplete="current-password"
              @keydown.enter.prevent="submitDeleteAccount"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px;">
          <el-button @click="deleteAccountDialogVisible = false">取消</el-button>
          <el-button
              type="danger"
              :loading="submittingDeleteAccount"
              :disabled="!deleteAccountPwd.trim()"
              @click="submitDeleteAccount"
          >
            确认申请注销
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {
  Avatar,
  Calendar,
  Camera,
  Check,
  CircleCheckFilled,
  DeleteFilled,
  Warning,
  Delete,
  EditPen,
  Female,
  Iphone,
  Key,
  Lock,
  Male,
  Message,
  Monitor,
  Plus,
  Document,
  Postcard,
  Promotion,
  TopRight,
  User,
  WarningFilled,
  ZoomIn
} from "@element-plus/icons-vue";
import { Refresh as AiRefreshIcon } from "@element-plus/icons-vue";
import { computed, onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import request from "@/utils/request.js";
import { buildApiUrl } from "@/utils/apiBase.js";

const uploadActionUrl = buildApiUrl('/files/upload');
import { ElMessage, ElMessageBox } from "element-plus";
import defaultAvatar from "@/assets/avatar.jpg";
import { useThemePalette } from "@/utils/theme.js";

import { validatePasswordRule, validatePhoneRule, validateEmailRule } from "@/utils/validator.js";
import { getStoredLoginUser, updateStoredLoginUser } from "@/utils/auth.js";
import { formatSessionTime, getSessionStatusMeta } from "@/utils/sessionFormat.js";
import AiModelLogo from "@/components/AiModelLogo.vue";
import {
  DEFAULT_AI_BASE_URL,
  DEFAULT_AI_MODEL_ID,
  DEFAULT_REASONING_EFFORT,
  REASONING_EFFORT_OPTIONS,
  buildDashedLabel,
  formatAiModelDisplay,
  normalizeReasoningEffort,
  notifyAiConfigChanged,
  setSiteModelMappings
} from "@/utils/aiModel.js";
import { useAuthTransition } from "@/composables/useAuthTransition.js";

const route = useRoute();
const router = useRouter();
const emit = defineEmits(["updateUser"]);
const { fontSizePresets, activeFontSize: currentFontSize, applyGlobalFontSize } = useThemePalette();
const { logoutWithSplash } = useAuthTransition();

const handleFontSizeChange = (val) => {
  applyGlobalFontSize(val);
  ElMessage.success(`网站字号已切换为 ${val}`);
};

const data = reactive({
  user: getStoredLoginUser(),
  form: {},
  formVisible: false,
  rules: {
    username: [{ required: true, message: "请输入有效的用户名", trigger: "blur" }],
    phone: [{ validator: validatePhoneRule, trigger: "blur" }],
    email: [{ validator: validateEmailRule, trigger: "blur" }]
  }
});

const editForm = reactive({});
const formRef = ref();
const hasStoredKey = ref(false);
const newApiKeyInput = ref("");
const savingKey = ref(false);

const aiPrefs = reactive({
  baseUrl: "",
  defaultBaseUrl: DEFAULT_AI_BASE_URL,
  modelId: DEFAULT_AI_MODEL_ID,
  reasoningEffort: DEFAULT_REASONING_EFFORT
});
const fetchedModels = ref([]);
const modelsFetchError = ref("");
const fetchingModels = ref(false);
const savingAiConfig = ref(false);
const mappingRevision = ref(0);

const aiBaseUrlPlaceholder = computed(() =>
  `默认端点：${aiPrefs.defaultBaseUrl || DEFAULT_AI_BASE_URL}（留空则使用默认）`
);

const selectedModelDisplay = computed(() => {
  void mappingRevision.value;
  return formatAiModelDisplay(aiPrefs.modelId || DEFAULT_AI_MODEL_ID);
});

const modelOptions = computed(() => {
  void mappingRevision.value;
  const seen = new Set();
  const list = [];
  const pushItem = (raw) => {
    const base = formatAiModelDisplay(typeof raw === "string" ? raw : (raw?.id || ""));
    const displayName = typeof raw === "object" && raw?.displayName ? raw.displayName : base.displayName;
    const badge = typeof raw === "object" && raw?.badge !== undefined ? raw.badge : base.badge;
    const formatted = {
      ...base,
      displayName,
      badge,
      dashedLabel: (typeof raw === "object" && raw?.dashedLabel) ? raw.dashedLabel : buildDashedLabel(displayName, badge, base.id),
      brandKey: (typeof raw === "object" && raw?.brandKey) ? raw.brandKey : base.brandKey
    };
    if (!formatted.id || seen.has(formatted.id)) return;
    seen.add(formatted.id);
    list.push(formatted);
  };

  fetchedModels.value.forEach(pushItem);
  if (aiPrefs.modelId) {
    pushItem(aiPrefs.modelId);
  }
  if (!list.length) {
    pushItem("deepseek-chat");
    pushItem("deepseek-v4-pro");
    pushItem("deepseek-reasoner");
  }
  return list;
});

const roleLabel = computed(() => {
  if (data.user.perm === 15) return "超级管理员";
  if (data.user.perm >= 10) return "系统管理员";
  return "个人理财账户";
});

// 手机号与邮箱隐私脱敏展示
const maskPhone = (phone) => {
  if (!phone) return "未绑定手机号";
  const str = String(phone).trim();
  if (str.length >= 7) {
    return str.slice(0, 3) + "****" + str.slice(-4);
  }
  return str;
};

const maskEmail = (email) => {
  if (!email) return "未绑定邮箱";
  const str = String(email).trim();
  const atIdx = str.indexOf("@");
  if (atIdx <= 0) return str;
  const local = str.slice(0, atIdx);
  const domain = str.slice(atIdx);
  if (local.length <= 2) {
    return local.slice(0, 1) + "***" + domain;
  }
  return local.slice(0, 2) + "****" + local.slice(-1) + domain;
};

// 根据出生日期计算星座信息
const zodiacInfo = computed(() => {
  const birth = data.form.birth;
  if (!birth) return null;
  const parts = String(birth).split(/[-/]/);
  if (parts.length < 3) return null;
  const m = parseInt(parts[1], 10);
  const d = parseInt(parts[2], 10);
  if (!m || !d) return null;
  const md = m * 100 + d;

  const list = [
    { name: "摩羯座", symbol: "♑", range: "12.22-01.19", element: "土象星座", test: (v) => v >= 1222 || v <= 119 },
    { name: "水瓶座", symbol: "♒", range: "01.20-02.18", element: "风象星座", test: (v) => v >= 120 && v <= 218 },
    { name: "双鱼座", symbol: "♓", range: "02.19-03.20", element: "水象星座", test: (v) => v >= 219 && v <= 320 },
    { name: "白羊座", symbol: "♈", range: "03.21-04.19", element: "火象星座", test: (v) => v >= 321 && v <= 419 },
    { name: "金牛座", symbol: "♉", range: "04.20-05.20", element: "土象星座", test: (v) => v >= 420 && v <= 520 },
    { name: "双子座", symbol: "♊", range: "05.21-06.21", element: "风象星座", test: (v) => v >= 521 && v <= 621 },
    { name: "巨蟹座", symbol: "♋", range: "06.22-07.22", element: "水象星座", test: (v) => v >= 622 && v <= 722 },
    { name: "狮子座", symbol: "♌", range: "07.23-08.22", element: "火象星座", test: (v) => v >= 723 && v <= 822 },
    { name: "处女座", symbol: "♍", range: "08.23-09.22", element: "土象星座", test: (v) => v >= 823 && v <= 922 },
    { name: "天秤座", symbol: "♎", range: "09.23-10.23", element: "风象星座", test: (v) => v >= 923 && v <= 1023 },
    { name: "天蝎座", symbol: "♏", range: "10.24-11.22", element: "水象星座", test: (v) => v >= 1024 && v <= 1122 },
    { name: "射手座", symbol: "♐", range: "11.23-12.21", element: "火象星座", test: (v) => v >= 1123 && v <= 1221 }
  ];
  return list.find((item) => item.test(md)) || null;
});

const getUpdateEndpoint = () => {
  if (data.user.role === "USER") return "/users/" + data.user.id;
  if (data.user.perm >= 10) return "/admins/" + data.user.id;
  return null;
};

const syncLocalStorageUser = (patch = {}) => {
  const patchData = {
    ...data.form,
    ...patch,
    token: data.user.token,
    role: data.user.role,
    hasApiKey: hasStoredKey.value
  };
  delete patchData.apiKey;
  data.user = updateStoredLoginUser(patchData);
  emit("updateUser");
};

const loadProfile = () => {
  const url =
    data.user.role === "USER"
      ? "/users/" + data.user.id
      : data.user.perm >= 10
      ? "/admins/" + data.user.id
      : null;
  if (!url) return;

  request.get(url).then((res) => {
    if (res.code === 200 && res.data) {
      hasStoredKey.value = !!(res.data.hasApiKey || res.data.apiKey);
      // 不保留任何 sk-xxxx 掩码字符串
      res.data.apiKey = "";
      data.form = res.data;
    }
  });
};

const openEditDialog = () => {
  Object.assign(editForm, JSON.parse(JSON.stringify(data.form)));
  editForm.apiKey = "";
  data.formVisible = true;
};

const handleQuickAvatarSuccess = (res) => {
  if (!res?.data) return;
  const api = getUpdateEndpoint();
  if (!api) return;
  const payload = { ...data.form, avatar: res.data, apiKey: null };
  request.put(api, payload).then((r) => {
    if (r.code === 200) {
      data.form.avatar = res.data;
      syncLocalStorageUser({ avatar: res.data });
      ElMessage.success("头像已更新");
    }
  });
};

const handleDialogAvatarSuccess = (res) => {
  if (res?.data) {
    editForm.avatar = res.data;
  }
};

const updateUserProfile = () => {
  formRef.value?.validate((valid) => {
    if (!valid) return;
    const api = getUpdateEndpoint();
    if (!api) return;
    const payload = { ...editForm, apiKey: null };
    request.put(api, payload).then((res) => {
      if (res.code === 200) {
        ElMessage.success("个人资料已保存");
        loadProfile();
        syncLocalStorageUser(editForm);
        data.formVisible = false;
      } else {
        ElMessage.error(res.msg || "保存失败");
      }
    });
  });
};

// ==================== 加载、拉取与保存 AI 模型及 API Key 配置 ====================
/**
 * 加载当前账户的 AI 端点、激活模型与思考强度偏好。
 */
const loadAiPreferences = async () => {
  try {
    const mapRes = await request.get("/deepseek/model-mappings");
    if (mapRes.code === 200 && Array.isArray(mapRes.data?.mappings)) {
      setSiteModelMappings(mapRes.data.mappings);
      mappingRevision.value++;
    }
  } catch {
    // 忽略映射拉取异常，自动使用内置规则
  }
  try {
    const res = await request.get("/deepseek/preferences");
    if (res.code === 200 && res.data) {
      aiPrefs.baseUrl = res.data.baseUrl || "";
      aiPrefs.defaultBaseUrl = res.data.defaultBaseUrl || DEFAULT_AI_BASE_URL;
      aiPrefs.modelId = res.data.modelId || DEFAULT_AI_MODEL_ID;
      aiPrefs.reasoningEffort = normalizeReasoningEffort(res.data.reasoningEffort);
      notifyAiConfigChanged({
        baseUrl: res.data.effectiveBaseUrl || res.data.baseUrl || aiPrefs.defaultBaseUrl,
        modelId: aiPrefs.modelId,
        model: res.data.model,
        build: res.data.build,
        dashedLabel: res.data.dashedLabel,
        brandKey: res.data.brandKey,
        reasoningEffort: aiPrefs.reasoningEffort
      });
    }
  } catch (e) {
    // 偏好加载失败时保留默认配置，不影响个人中心其余资料展示
  }
};

/**
 * 向目标端点拉取模型列表（支持使用尚未保存的临时 API Key 与 Base URL）。
 */
const fetchAvailableModels = async () => {
  const tempKey = newApiKeyInput.value.trim();
  if (!tempKey && !hasStoredKey.value) {
    ElMessage.warning("请先输入或保存 API Key 后再获取模型");
    return;
  }
  fetchingModels.value = true;
  modelsFetchError.value = "";
  try {
    const res = await request.post("/deepseek/models", {
      baseUrl: aiPrefs.baseUrl.trim(),
      ...(tempKey ? { apiKey: tempKey } : {})
    });
    if (res.code === 200 && res.data) {
      const models = Array.isArray(res.data.models) ? res.data.models : [];
      fetchedModels.value = models;
      if (!models.length) {
        modelsFetchError.value = "端点返回列表为空，可在上方输入框手动输入模型 ID";
        ElMessage.warning(modelsFetchError.value);
      } else {
        if (!aiPrefs.modelId) {
          aiPrefs.modelId = models[0].id;
        }
        ElMessage.success(`已获取 ${models.length} 个模型`);
      }
    } else {
      modelsFetchError.value = res.msg || "获取模型失败";
      ElMessage.error(modelsFetchError.value);
    }
  } catch (e) {
    modelsFetchError.value = "获取模型失败，请检查端点地址与网络连接";
    ElMessage.error(modelsFetchError.value);
  } finally {
    fetchingModels.value = false;
  }
};

/**
 * 保存 AI 配置（若填写了新密钥则同步加密保存 API Key，并保存端点、模型与思考强度）。
 */
const saveAiConfiguration = async () => {
  const trimmedKey = newApiKeyInput.value.trim();
  savingAiConfig.value = true;
  try {
    if (trimmedKey) {
      const api = getUpdateEndpoint();
      if (!api) return;
      const keyRes = await request.put(api, {
        id: data.user.id,
        perm: data.user.perm,
        username: data.form.username || data.user.username,
        apiKey: trimmedKey
      });
      if (keyRes.code !== 200) {
        ElMessage.error(keyRes.msg || "密钥保存失败");
        return;
      }
      hasStoredKey.value = true;
      newApiKeyInput.value = "";
      syncLocalStorageUser();
    }

    const prefRes = await request.post("/deepseek/preferences", {
      baseUrl: aiPrefs.baseUrl.trim(),
      modelId: (aiPrefs.modelId || DEFAULT_AI_MODEL_ID).trim(),
      reasoningEffort: normalizeReasoningEffort(aiPrefs.reasoningEffort)
    });
    if (prefRes.code === 200 && prefRes.data) {
      aiPrefs.baseUrl = prefRes.data.baseUrl || "";
      aiPrefs.defaultBaseUrl = prefRes.data.defaultBaseUrl || DEFAULT_AI_BASE_URL;
      aiPrefs.modelId = prefRes.data.modelId || DEFAULT_AI_MODEL_ID;
      aiPrefs.reasoningEffort = normalizeReasoningEffort(prefRes.data.reasoningEffort);
      notifyAiConfigChanged({
        baseUrl: prefRes.data.effectiveBaseUrl || prefRes.data.baseUrl || aiPrefs.defaultBaseUrl,
        modelId: aiPrefs.modelId,
        model: prefRes.data.model,
        build: prefRes.data.build,
        dashedLabel: prefRes.data.dashedLabel,
        brandKey: prefRes.data.brandKey,
        reasoningEffort: aiPrefs.reasoningEffort
      });
      ElMessage.success(trimmedKey ? "API 密钥与模型配置已保存" : "模型配置已保存");
    } else {
      ElMessage.error(prefRes.msg || "模型配置保存失败");
    }
  } finally {
    savingAiConfig.value = false;
  }
};

const clearStoredApiKey = () => {
  ElMessageBox.confirm(
    "确定要清除当前账户已加密保存的 DeepSeek API 密钥吗？",
    "清除密钥确认",
    {
      confirmButtonText: "确认清除",
      cancelButtonText: "取消",
      type: "warning"
    }
  )
    .then(async () => {
      const api = getUpdateEndpoint();
      if (!api) return;
      savingKey.value = true;
      try {
        const payload = {
          id: data.user.id,
          perm: data.user.perm,
          username: data.form.username || data.user.username,
          apiKey: "__CLEAR__"
        };
        const res = await request.put(api, payload);
        if (res.code === 200) {
          hasStoredKey.value = false;
          newApiKeyInput.value = "";
          syncLocalStorageUser();
          ElMessage.success("已清除存储的 API 密钥");
        } else {
          ElMessage.error(res.msg || "操作失败");
        }
      } finally {
        savingKey.value = false;
      }
    })
    .catch(() => {});
};

// ==================== 修改登录密码弹窗逻辑 ====================
const deleteClickCount = ref(0);
let deleteClickTimer = null;
const deleteAccountDialogVisible = ref(false);
const deleteAccountPwd = ref('');
const submittingDeleteAccount = ref(false);

const handleDeleteAccountClick = () => {
  if (deleteClickCount.value === 0) {
    deleteClickCount.value = 1;
    ElMessage.warning('危险操作：请再次点击按钮以确认打开注销验证');
    clearTimeout(deleteClickTimer);
    deleteClickTimer = setTimeout(() => {
      deleteClickCount.value = 0;
    }, 4000);
  } else {
    clearTimeout(deleteClickTimer);
    deleteClickCount.value = 0;
    deleteAccountPwd.value = '';
    deleteAccountDialogVisible.value = true;
  }
};

const submitDeleteAccount = async () => {
  if (!deleteAccountPwd.value.trim()) {
    ElMessage.warning('请输入密码以完成身份验证');
    return;
  }
  submittingDeleteAccount.value = true;
  try {
    const res = await request.post('/users/deregister', {
      pwd: deleteAccountPwd.value.trim()
    });
    submittingDeleteAccount.value = false;
    if (res.code === 200) {
      deleteAccountDialogVisible.value = false;
      logoutWithSplash({
        notifyBackend: false,
        hint: '账户已进入 7 天注销冷静期，正在退回安全登录…',
        onAfterReveal: () => {
          ElMessage.success('已开启 7 天注销冷静期，期间重新登录可随时取消注销');
        }
      });
    } else {
      ElMessage.error(res.msg || '注销失败，请核对密码是否正确');
    }
  } catch (err) {
    submittingDeleteAccount.value = false;
    ElMessage.error(err?.response?.data?.msg || '网络异常，注销失败');
  }
};

const pwdDialogVisible = ref(false);
const submittingPwd = ref(false);
const loginSessions = ref([]);
const loadingSessions = ref(false);
const revokingSessionId = ref(null);
const revokingOthers = ref(false);

const activeSessionCount = computed(() =>
  loginSessions.value.filter((item) => item?.status === "ACTIVE").length
);
const otherActiveSessionCount = computed(() =>
  loginSessions.value.filter((item) => item?.status === "ACTIVE" && !item?.current).length
);

const loadLoginSessions = async () => {
  loadingSessions.value = true;
  try {
    const res = await request.get("/auth/sessions");
    if (res.code === 200) {
      loginSessions.value = Array.isArray(res.data?.list) ? res.data.list : [];
    } else {
      loginSessions.value = [];
    }
  } catch {
    loginSessions.value = [];
  } finally {
    loadingSessions.value = false;
  }
};

const revokeSingleSession = async (row) => {
  if (!row?.id || row.current) return;
  try {
    await ElMessageBox.confirm(
      `确定撤销设备「${row.deviceName || "未知设备"} (${row.clientIp || "-"})」的登录信任吗？撤销后该设备上的现有登录状态将立即失效。`,
      "撤销设备信任",
      { confirmButtonText: "确认撤销", cancelButtonText: "取消", type: "warning" }
    );
  } catch {
    return;
  }
  revokingSessionId.value = row.id;
  try {
    const res = await request.delete(`/auth/sessions/${row.id}`);
    if (res.code === 200) {
      ElMessage.success("已撤销该设备登录信任");
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || "撤销失败");
    }
  } finally {
    revokingSessionId.value = null;
  }
};

const revokeAllOtherSessions = async () => {
  if (otherActiveSessionCount.value <= 0) return;
  try {
    await ElMessageBox.confirm(
      `确定下线除本机外的其他 ${otherActiveSessionCount.value} 台在线设备吗？所有其他设备将需要重新登录。`,
      "下线其他全部设备",
      { confirmButtonText: "确认下线", cancelButtonText: "取消", type: "warning" }
    );
  } catch {
    return;
  }
  revokingOthers.value = true;
  try {
    const res = await request.delete("/auth/sessions/others");
    if (res.code === 200) {
      const cnt = res.data?.revokedCount ?? 0;
      ElMessage.success(cnt > 0 ? `已下线其他 ${cnt} 台设备` : "暂无其他在线设备");
      await loadLoginSessions();
    } else {
      ElMessage.error(res.msg || "操作失败");
    }
  } finally {
    revokingOthers.value = false;
  }
};
const pwdFormRef = ref();
const pwdForm = reactive({
  pwd: "",
  newPwd: "",
  confirmPwd: ""
});

const validateConfirmPwd = (rule, value, callback) => {
  if (!value) {
    callback(new Error("请再次确认新密码"));
  } else if (value !== pwdForm.newPwd) {
    callback(new Error("两次输入的新密码不一致"));
  } else {
    callback();
  }
};

const pwdRules = {
  pwd: [{ required: true, message: "请输入当前旧密码", trigger: "blur" }],
  newPwd: [
    { required: true, message: "请输入新密码", trigger: "blur" },
    { validator: validatePasswordRule, trigger: "blur" }
  ],
  confirmPwd: [{ validator: validateConfirmPwd, trigger: "blur" }]
};

const openPwdDialog = () => {
  pwdForm.pwd = "";
  pwdForm.newPwd = "";
  pwdForm.confirmPwd = "";
  pwdDialogVisible.value = true;
};

const submitPwdChange = () => {
  pwdFormRef.value?.validate((valid) => {
    if (!valid) return;
    submittingPwd.value = true;
    const payload = {
      id: data.user.id,
      perm: data.user.perm,
      role: data.user.role,
      username: data.user.username,
      pwd: pwdForm.pwd,
      newPwd: pwdForm.newPwd
    };
    request
      .put("/password", payload)
      .then((res) => {
        if (res.code === 200) {
          pwdDialogVisible.value = false;
          logoutWithSplash({
            hint: "密码已更新，正在安全退出会话…",
            onAfterReveal: () => {
              ElMessage.success("密码修改成功，请重新登录");
            }
          });
        } else {
          ElMessage.error(res.msg || "密码修改失败");
        }
      })
      .finally(() => {
        submittingPwd.value = false;
      });
  });
};

watch(
  () => route.query.action,
  (act) => {
    if (act === "pwd") {
      openPwdDialog();
      router.replace({ path: "/main/stats" });
    }
  },
  { immediate: true }
);

onMounted(() => {
  applyGlobalFontSize(currentFontSize.value);
  loadProfile();
  loadAiPreferences();
  loadLoginSessions();
});
</script>

<style scoped>
.personal-bento-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1220px;
  margin: 0 auto;
  padding-bottom: 36px;
}

/* ================= 顶部云母个人名片 Hero 横幅 ================= */
.profile-hero-card {
  position: relative;
  overflow: hidden;
  padding: 26px 30px;
  border-radius: 20px;
  background: var(--mica-bg-light);
  backdrop-filter: blur(24px) saturate(180%);
  -webkit-backdrop-filter: blur(24px) saturate(180%);
  border: 1px solid rgba(var(--theme-rgb), 0.22);
  box-shadow: var(--mica-shadow-light);
}

html.dark .profile-hero-card {
  background: var(--mica-bg-dark);
  border-color: rgba(255, 255, 255, 0.09);
  box-shadow: var(--mica-shadow-dark);
}

.hero-ambient-glow {
  position: absolute;
  top: -60%;
  right: -8%;
  width: 380px;
  height: 380px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(var(--theme-rgb), 0.18) 0%, transparent 70%);
  pointer-events: none;
}

.hero-main-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.avatar-ring-wrap {
  position: relative;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  padding: 2px;
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  box-shadow: 0 10px 25px -6px rgba(var(--theme-rgb), 0.4);
  cursor: pointer;
  overflow: hidden;
}

.hero-avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  border: 2px solid var(--el-bg-color);
}

.avatar-hover-mask {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.58);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  font-size: 11px;
  opacity: 0;
  transition: opacity 0.22s ease;
}

.avatar-ring-wrap:hover .avatar-hover-mask {
  opacity: 1;
}

.identity-column {
  flex: 1;
  min-width: 240px;
}

.name-badge-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.display-name {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--el-text-color-primary);
}

.role-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.24);
}

.security-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(245, 158, 11, 0.12);
  color: #f59e0b;
}

.security-pill .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.security-pill.is-ready {
  background: rgba(16, 185, 129, 0.12);
  color: #10b981;
}

.bio-line {
  margin: 0 0 12px 0;
  font-size: 13.5px;
  color: var(--el-text-color-secondary);
  line-height: 1.55;
}

.quick-meta-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  padding: 4px 11px;
  border-radius: 8px;
  background: rgba(148, 163, 184, 0.1);
  color: var(--el-text-color-regular);
}

.hero-cta-column {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.hero-btn {
  min-width: 148px;
  height: 38px;
  border-radius: 10px !important;
  font-weight: 600;
  margin: 0 !important;
}

/* ================= 下方 Bento 双栏面板 ================= */
.bento-panel {
  padding: 22px 24px;
  border-radius: 18px;
  background: var(--table-row-bg, #f6f9fe);
  border: 1px solid var(--table-border-color, #d3e1f4);
  box-shadow: var(--mica-shadow-light);
}

html.dark .bento-panel {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: var(--mica-shadow-dark);
}

.profile-detail-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.16);
}

.ai-config-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ai-field-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.ai-field-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.ai-field-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}

.ai-fetch-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ai-model-select {
  flex: 1;
  min-width: 0;
}

.ai-fetch-btn {
  flex-shrink: 0;
  border-radius: 10px !important;
  font-weight: 600;
}

.ai-model-option-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.ai-option-display {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
}

.ai-option-raw {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.ai-fetch-error {
  font-size: 12px;
  color: var(--el-color-danger);
}

.ai-effort-pills {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.ai-effort-pill {
  height: 34px;
  border-radius: 10px;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--el-bg-color);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.ai-effort-pill:hover {
  border-color: rgba(var(--theme-rgb), 0.45);
  color: var(--el-color-primary);
}

.ai-effort-pill.is-active {
  background: rgba(var(--theme-rgb), 0.12);
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  box-shadow: 0 2px 8px rgba(var(--theme-rgb), 0.14);
}

html.dark .ai-effort-pill {
  border-color: var(--table-border-color, #1e2c46);
  background: rgba(15, 23, 42, 0.55);
}

.panel-title-group {
  display: flex;
  align-items: center;
  gap: 12px;
}

.panel-icon-box {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.panel-title {
  margin: 0 0 2px 0;
  font-size: 16px;
  font-weight: 700;
}

.panel-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.info-tiles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(210px, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.info-tile {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 14px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  transition: all 0.22s ease;
}

html.dark .info-tile {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.info-tile:hover {
  border-color: rgba(var(--theme-rgb), 0.32);
  background: rgba(var(--theme-rgb), 0.05);
  transform: translateY(-2px);
}

.tile-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: rgba(var(--theme-rgb), 0.1);
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  flex-shrink: 0;
}

.zodiac-tile {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.12), rgba(var(--theme-rgb), 0.04));
  border-color: rgba(var(--theme-rgb), 0.28);
}

.zodiac-icon {
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  color: #ffffff;
  font-size: 18px;
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.28);
}

.tile-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.tile-label {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.tile-value {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bio-showcase-box {
  margin-top: 0;
  padding: 14px 16px;
  border-radius: 14px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px dashed rgba(var(--theme-rgb), 0.35);
  transition: all 0.22s ease;
}

html.dark .bio-showcase-box {
  background: var(--table-row-alt-bg, #101829);
  border-color: rgba(var(--theme-rgb), 0.35);
}

.vault-guide-box {
  margin-bottom: 14px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(var(--theme-rgb), 0.06);
  border: 1px solid rgba(var(--theme-rgb), 0.18);
  font-size: 12.5px;
  color: var(--el-text-color-regular);
}

.guide-box-content {
  display: flex;
  align-items: center;
  gap: 8px;
  line-height: 1.5;
  flex-wrap: wrap;
}

.guide-lead-icon {
  color: var(--el-color-primary);
  font-size: 15px;
  flex-shrink: 0;
}

.guide-text {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.deepseek-portal-link {
  display: inline-flex;
  align-items: center;
  color: var(--el-color-primary);
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 3px;
  transition: opacity 0.2s ease;
}

.deepseek-portal-link:hover {
  opacity: 0.8;
}

.bio-box-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-color-primary);
  margin-bottom: 6px;
}

.bio-box-content {
  font-size: 13.5px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
}

/* ================= 右栏：密钥金库与密码安全 ================= */
.right-security-stack {
  display: flex;
  flex-direction: column;
  gap: 20px;
  height: 100%;
}

.vault-status-banner {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 14px;
  background: rgba(245, 158, 11, 0.09);
  border: 1px solid rgba(245, 158, 11, 0.28);
  margin-bottom: 16px;
}

.vault-status-banner.is-active {
  background: rgba(16, 185, 129, 0.09);
  border-color: rgba(16, 185, 129, 0.28);
}

.vault-shield-icon {
  color: #f59e0b;
  margin-top: 2px;
}

.vault-status-banner.is-active .vault-shield-icon {
  color: #10b981;
}

.vault-main-line {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  margin-bottom: 4px;
}

.vault-sub-line {
  font-size: 12px;
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.vault-input-area {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.vault-btn-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  padding-top: 4px;
}

.vault-btn-row :deep(.vault-action-btn) {
  border-radius: 10px !important;
  font-weight: 600;
  min-width: 124px;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.vault-btn-row :deep(.vault-save-btn) {
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.25);
}

.vault-btn-row :deep(.vault-action-btn:hover:not(:disabled)) {
  transform: translateY(-1px);
}

.security-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
}

.pwd-dialog-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: rgba(var(--theme-rgb), 0.08);
  color: var(--el-color-primary);
  font-size: 12.5px;
}

.avatar-uploader {
  width: 100%;
  display: flex;
  justify-content: center;
  margin-bottom: 18px;
}

.avatar-uploader .avatar {
  width: 92px;
  height: 92px;
  border-radius: 50%;
  object-fit: cover;
  display: block;
}
</style>

<style>
.avatar-uploader .el-upload {
  border: 1px dashed var(--el-border-color);
  border-radius: 50%;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: var(--el-transition-duration-fast);
}

.avatar-uploader .el-upload:hover {
  border-color: var(--el-color-primary);
}

.el-icon.avatar-uploader-icon {
  font-size: 24px;
  color: #8c939d;
  width: 92px;
  height: 92px;
  text-align: center;
}

.danger-zone-card {
  border: 1px solid rgba(239, 68, 68, 0.38) !important;
  background: rgba(239, 68, 68, 0.035) !important;
  transition: all 0.25s ease;
}

.danger-zone-card:hover {
  border-color: rgba(239, 68, 68, 0.72) !important;
  box-shadow: 0 4px 18px rgba(239, 68, 68, 0.1) !important;
}

.danger-icon-box {
  background: rgba(239, 68, 68, 0.12) !important;
  color: #ef4444 !important;
}

.danger-title {
  color: #ef4444 !important;
}

.sessions-panel {
  width: 100%;
  box-sizing: border-box;
}

.sessions-head {
  flex-wrap: wrap;
  gap: 12px;
}

.sessions-icon-box {
  background: rgba(14, 165, 233, 0.12) !important;
  color: #0284c7 !important;
}

.sessions-head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.session-device-cell {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.session-device-name {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.session-muted-note {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>