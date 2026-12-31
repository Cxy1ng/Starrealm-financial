<template>
  <div class="personal-bento-page">
    <PageSkeleton v-if="showSkeleton" variant="profile" />
    <template v-else>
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
            <div class="avatar-ring-wrap" :class="{ 'ring-super-admin': data.user.perm === 15, 'ring-admin': data.user.perm >= 10 && data.user.perm < 15, 'ring-user': !data.user.perm || data.user.perm < 10 }" :title="t('personal.avatarUploadTip')">
              <el-avatar
                  :size="92"
                  :src="data.form.avatar || data.user.avatar || defaultAvatar"
                  class="hero-avatar-img"
              >
                <img
                    v-if="data.form.avatar || data.user.avatar"
                    :src="IMAGE_FALLBACK_SRC"
                    :alt="t('auth.avatarLoadFail')"
                    class="sr-img-fallback"
                />
              </el-avatar>
              <div class="avatar-hover-mask">
                <el-icon :size="20"><Camera /></el-icon>
                <span>{{ t('personal.avatarChangeShort') }}</span>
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
              {{ hasStoredKey ? t('personal.apiEnabledBadge') : t('personal.apiNotConfiguredBadge') }}
            </span>
          </div>
          <p class="bio-line" v-if="data.user.role === 'USER'">
            {{ data.form.descriptiontext || t('personal.defaultUserBio') }}
          </p>
          <p class="bio-line" v-else>
            {{ t('personal.adminBioLine') }}
          </p>
        </div>

        <div class="hero-cta-column">
          <el-button type="primary" class="hero-btn" @click="openEditDialog">
            <el-icon style="margin-right: 6px"><EditPen /></el-icon>{{ t('personal.editProfileBtn') }}
          </el-button>
          <el-button class="hero-btn secondary-btn" @click="openPwdDialog">
            <el-icon style="margin-right: 6px"><Lock /></el-icon>{{ t('personal.changePwdBtn') }}
          </el-button>
        </div>
      </div>
    </div>

    <!-- ================= 下方双栏 Bento 网格：左栏账户档案与活跃概况 + 右栏安全中心与 AI 密钥金库 ================= -->
    <el-row :gutter="20" class="bento-grid-row stagger-2">
      <!-- 左栏：基本资料详情磁贴（普通用户在个人简介下方嵌入全站活跃概况卡片） -->
      <el-col :xs="24" :lg="14">
        <div class="left-profile-stack" :class="{ 'is-admin-stretch': data.user.role !== 'USER' }">
        <div class="bento-panel profile-detail-panel" :class="{ 'is-full-height': data.user.role !== 'USER' }">
          <div class="panel-head">
            <div class="panel-title-group">
              <div class="panel-icon-box">
                <el-icon :size="18"><Postcard /></el-icon>
              </div>
              <div>
                <h3 class="panel-title">{{ t('personal.basicInfoTitle') }}</h3>
                <span class="panel-sub">{{ t('personal.basicInfoSub') }}</span>
              </div>
            </div>
            <el-button type="primary" link @click="openEditDialog">
              <el-icon style="margin-right: 4px"><EditPen /></el-icon>{{ t('personal.modifyBtn') }}
            </el-button>
          </div>

          <div class="info-tiles-grid">
            <div class="info-tile">
              <div class="tile-icon"><el-icon><User /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">{{ t('personal.fields.username') }}</span>
                <span class="tile-value num-font">{{ data.form.username || data.user.username || '-' }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Avatar /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">{{ t('personal.fields.nickname') }}</span>
                <span class="tile-value">{{ data.form.nickname || '-' }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Iphone /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">{{ t('personal.fields.phone') }}</span>
                <span class="tile-value num-font">{{ maskPhone(data.form.phone) }}</span>
              </div>
            </div>

            <div class="info-tile">
              <div class="tile-icon"><el-icon><Message /></el-icon></div>
              <div class="tile-body">
                <span class="tile-label">{{ t('personal.fields.email') }}</span>
                <span class="tile-value num-font email-tile-value">{{ maskEmail(data.form.email) }}</span>
              </div>
            </div>

            <template v-if="data.user.role === 'USER'">
              <div class="info-tile">
                <div class="tile-icon">
                  <el-icon><Female v-if="data.form.sex === '女'" /><Male v-else /></el-icon>
                </div>
                <div class="tile-body">
                  <span class="tile-label">{{ t('personal.fields.gender') }}</span>
                  <span class="tile-value">{{ data.form.sex ? translateGender(data.form.sex, currentLocaleRef) : t('personal.notSet') }}</span>
                </div>
              </div>

              <div class="info-tile">
                <div class="tile-icon"><el-icon><Calendar /></el-icon></div>
                <div class="tile-body">
                  <span class="tile-label">{{ t('personal.fields.birthday') }}</span>
                  <span class="tile-value num-font">{{ data.form.birth ? formatLocalizedDate(data.form.birth, localePrefsRef) : t('personal.notSet') }}</span>
                </div>
              </div>

              <!-- 设置了出生日期的用户专属星座小卡片 -->
              <div v-if="zodiacInfo" class="info-tile zodiac-tile">
                <div class="tile-icon zodiac-icon">{{ zodiacInfo.symbol }}</div>
                <div class="tile-body">
                  <span class="tile-label">{{ t('personal.fields.zodiac') }}</span>
                  <span class="tile-value">{{ translateZodiac(zodiacInfo.name, currentLocaleRef) }} · {{ t(`theme.zodiacElements.${zodiacInfo.elementKey}`) }} ({{ zodiacInfo.range }})</span>
                </div>
              </div>
            </template>
          </div>

          <div v-if="data.user.role === 'USER'" class="bio-showcase-box">
            <div class="bio-box-label">
              <el-icon style="margin-right: 5px; vertical-align: -2px;"><Document /></el-icon>
              {{ t('personal.fields.bio') }}
            </div>
            <div class="bio-box-content">
              {{ data.form.descriptiontext || t('personal.bioEmpty') }}
            </div>
          </div>
          <div v-else class="bio-showcase-box">
            <div class="bio-box-label">
              <el-icon style="margin-right: 5px; vertical-align: -2px;"><Document /></el-icon>
              {{ t('personal.adminPermLabel') }}
            </div>
            <div class="bio-box-content">
              {{ t('personal.adminPermDesc') }}
            </div>
          </div>
        </div>
        <PersonalActivityCard v-if="data.user.role === 'USER'" />
        </div>
      </el-col>

      <!-- 右栏：安全中心 & DeepSeek 密钥加密金库 -->
      <el-col :xs="24" :lg="10">
        <div class="right-security-stack">
          <!-- 卡片 1：API 与模型配置（密钥独立加密存储，不展示明文） -->
          <div class="bento-panel vault-panel">
            <div class="panel-head vault-panel-head">
              <div class="panel-title-group">
                <div class="panel-icon-box vault-icon">
                  <el-icon :size="18"><Key /></el-icon>
                </div>
                <div class="vault-title-text">
                  <h3 class="panel-title">{{ t('personal.apiTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.apiSub') }}</span>
                </div>
              </div>

              <div class="vault-head-actions">
                <el-popconfirm
                    v-if="hasStoredKey"
                    :width="248"
                    :confirm-button-text="t('personal.clearConfirmBtn')"
                    :cancel-button-text="t('common.cancel')"
                    confirm-button-type="danger"
                    :icon="WarningFilled"
                    icon-color="#f59e0b"
                    :title="t('personal.clearConfirmTitle')"
                    @confirm="clearStoredApiKey"
                >
                  <template #reference>
                    <el-button
                        type="danger"
                        plain
                        size="small"
                        class="vault-head-btn vault-clear-btn"
                        :title="t('personal.clearStoredTip')"
                        :aria-label="t('personal.clearStoredTip')"
                        :loading="savingKey || savingAiConfig"
                    >
                      <el-icon v-if="!(savingKey || savingAiConfig)"><Delete /></el-icon>
                      <span class="vault-btn-label">{{ t('personal.clearStoredBtn') }}</span>
                    </el-button>
                  </template>
                </el-popconfirm>

                <el-button
                    type="primary"
                    size="small"
                    class="vault-head-btn vault-save-btn"
                    :title="t('personal.saveConfigBtn')"
                    :aria-label="t('personal.saveConfigBtn')"
                    :loading="savingAiConfig"
                    @click="saveAiConfiguration"
                >
                  <el-icon v-if="!savingAiConfig"><Check /></el-icon>
                  <span class="vault-btn-label">{{ t('personal.saveConfigBtn') }}</span>
                </el-button>
              </div>
            </div>

            <div class="vault-status-banner" :class="{ 'is-active': hasStoredKey }">
              <div class="vault-shield-icon">
                <el-icon :size="26"><CircleCheckFilled v-if="hasStoredKey" /><WarningFilled v-else /></el-icon>
              </div>
              <div class="vault-status-text">
                <div class="vault-main-line">
                  {{ hasStoredKey ? t('personal.keyConfiguredTitle') : t('personal.keyUnconfiguredTitle') }}
                </div>
                <div class="vault-sub-line">
                  {{ hasStoredKey ? t('personal.keyConfiguredDesc') : t('personal.keyUnconfiguredDesc') }}
                </div>
              </div>
            </div>

            <!-- API Key 获取引导（仅在未配置个人 API Key 时展示） -->
            <div v-if="!hasStoredKey" class="vault-guide-box">
              <div class="guide-box-content">
                <el-icon class="guide-lead-icon"><Promotion /></el-icon>
                <div class="guide-text">
                  <span>{{ t('personal.guidePrefix') }}</span>
                  <a
                    href="https://platform.deepseek.com/"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="deepseek-portal-link"
                  >
                    {{ t('personal.guideLinkText') }}
                    <el-icon :size="12" style="margin-left: 2px;"><TopRight /></el-icon>
                  </a>
                  <span>{{ t('personal.guideSuffix') }}</span>
                </div>
              </div>
            </div>

            <div class="vault-input-area ai-config-stack">
              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>{{ t('personal.endpointLabel') }}</span>
                  <span class="ai-field-hint">{{ t('personal.endpointHint', { url: aiPrefs.defaultBaseUrl }) }}</span>
                </div>
                <el-input
                    v-model="aiPrefs.baseUrl"
                    clearable
                    :placeholder="t('personal.endpointPlaceholder')"
                />
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>{{ t('personal.keyLabel') }}</span>
                  <span class="ai-field-hint">{{ t('personal.keyHintEncrypted') }}</span>
                </div>
                <el-input
                    v-model="newApiKeyInput"
                    type="password"
                    show-password
                    clearable
                    autocomplete="new-password"
                    :placeholder="hasStoredKey ? t('personal.keyPlaceholder') : t('personal.keyInputEmptyPlaceholder')"
                />
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>{{ t('personal.modelLabel') }}</span>
                  <span class="ai-field-hint">{{ t('personal.modelHint') }}</span>
                </div>
                <div class="ai-fetch-row">
                  <el-select
                      v-model="aiPrefs.modelId"
                      filterable
                      allow-create
                      default-first-option
                      :placeholder="t('personal.modelPlaceholder')"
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
                    {{ t('personal.fetchModelsBtn') }}
                  </el-button>
                </div>
                <div v-if="modelsFetchError" class="ai-fetch-error">{{ modelsFetchError }}</div>
              </div>

              <div class="ai-field-block">
                <div class="ai-field-label">
                  <span>{{ t('personal.effortLabel') }}</span>
                  <span class="ai-field-hint">{{ t('personal.effortHint') }}</span>
                </div>
                <div class="ai-effort-pills" role="radiogroup" :aria-label="t('personal.effortLabel')">
                  <button
                      v-for="opt in REASONING_EFFORT_OPTIONS"
                      :key="opt.value"
                      type="button"
                      class="ai-effort-pill"
                      :class="{ 'is-active': aiPrefs.reasoningEffort === opt.value }"
                      :title="t(`personal.effortOptions.${opt.value}.desc`)"
                      @click="aiPrefs.reasoningEffort = opt.value"
                  >
                    <span>{{ t(`personal.effortOptions.${opt.value}.label`) }}</span>
                  </button>
                </div>
              </div>
            </div>
          </div>

          <!-- 卡片 2：字体大小 -->
          <div class="bento-panel security-card">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box" style="background: rgba(16, 185, 129, 0.12); color: #10b981;">
                  <el-icon :size="18"><ZoomIn /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">{{ t('personal.fontSizeTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.fontSizeSub') }}</span>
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
                    :label="t(`theme.fontSizes.${opt.key}`)"
                    :value="opt.key"
                    :style="{ fontSize: opt.size, height: 'auto', lineHeight: '2.1', padding: '4px 16px' }"
                >
                  <span :style="{ fontSize: opt.size, fontWeight: currentFontSize === opt.key ? 700 : 500 }">
                    {{ t(`theme.fontSizes.${opt.key}`) }}
                  </span>
                </el-option>
              </el-select>
            </div>
          </div>

          <!-- 卡片 3：语言与地区（Scheme B · 3 列自适应网格 + 底部实时预览条） -->
          <div id="region-settings" class="bento-panel security-card region-settings-card">
            <div class="panel-head region-panel-head">
              <div class="panel-title-group">
                <div class="panel-icon-box region-icon-box">
                  <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <circle cx="12" cy="12" r="10" />
                    <path d="M2 12h20" />
                    <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
                  </svg>
                </div>
                <div>
                  <h3 class="panel-title">{{ t('personal.regionTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.regionSub') }}</span>
                </div>
              </div>
              <span v-if="regionSyncStatusText" class="region-sync-pill" :class="{ 'is-local': !regionSyncedToCloud }">
                <span class="sync-dot"></span>
                {{ regionSyncStatusText }}
              </span>
            </div>

            <div class="region-controls-grid">
              <div class="region-field-item">
                <label class="region-field-label">{{ t('personal.languageLabel') }}</label>
                <el-select
                    :model-value="localePrefsRef.locale"
                    class="region-select"
                    :loading="savingRegionPrefs"
                    @change="handleRegionLocaleChange"
                >
                  <template #prefix>
                    <FlagIcon :locale="localePrefsRef.locale" :width="18" :height="13" />
                  </template>
                  <el-option
                      v-for="opt in LOCALE_OPTIONS"
                      :key="opt.key"
                      :label="opt.nativeLabel"
                      :value="opt.key"
                  >
                    <div class="region-lang-option">
                      <FlagIcon :locale="opt.key" :width="18" :height="13" />
                      <span>{{ opt.nativeLabel }}</span>
                    </div>
                  </el-option>
                </el-select>
              </div>

              <div class="region-field-item">
                <label class="region-field-label">{{ t('personal.dateFormatLabel') }}</label>
                <el-select
                    :model-value="localePrefsRef.dateFormat"
                    class="region-select"
                    :disabled="savingRegionPrefs"
                    @change="handleRegionDateFormatChange"
                >
                  <el-option
                      v-for="fmtKey in SUPPORTED_DATE_FORMATS"
                      :key="fmtKey"
                      :label="t(`personal.dateFormatOptions.${fmtKey}`)"
                      :value="fmtKey"
                  />
                </el-select>
              </div>

              <div class="region-field-item">
                <label class="region-field-label">{{ t('personal.currencyLabel') }}</label>
                <el-select
                    :model-value="localePrefsRef.currency"
                    class="region-select"
                    :disabled="savingRegionPrefs"
                    @change="handleRegionCurrencyChange"
                >
                  <el-option
                      v-for="currKey in SUPPORTED_CURRENCIES"
                      :key="currKey"
                      :label="t(`personal.currencyOptions.${currKey}`)"
                      :value="currKey"
                  />
                </el-select>
              </div>
            </div>

            <div class="region-preview-bar">
              <span class="region-preview-label">{{ t('personal.previewLabel') }}</span>
              <div class="region-preview-values num-font">
                <span class="preview-chip">{{ t('personal.sampleSentence') }}</span>
                <span class="preview-chip is-money">{{ regionPreviewCurrency }}</span>
                <span class="preview-chip">{{ regionPreviewDate }}</span>
              </div>
            </div>
          </div>

          <!-- 卡片 4：密码安全 -->
          <div class="bento-panel security-card">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box lock-icon">
                  <el-icon :size="18"><Lock /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">{{ t('personal.pwdTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.pwdSub') }}</span>
                </div>
              </div>
              <el-button type="primary" plain @click="openPwdDialog">
                {{ t('personal.changePwdBtn') }}
              </el-button>
            </div>
          </div>

          <!-- 卡片 5：登录设备与有效会话独立入口 -->
          <div class="bento-panel security-card">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box sessions-icon-box">
                  <el-icon :size="18"><Monitor /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title">{{ t('personal.devicesTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.devicesSub', { count: activeSessionCount }) }}</span>
                </div>
              </div>
              <el-button type="primary" plain @click="goToSessionsPage">
                {{ t('personal.manageDevicesBtn') }}
              </el-button>
            </div>
          </div>

          <!-- 卡片 6：账户注销危险区域（仅普通用户可申请，进入 7 天注销冷静期） -->
          <div class="bento-panel security-card danger-zone-card" v-if="data.user.role === 'USER'">
            <div class="security-row">
              <div class="panel-title-group">
                <div class="panel-icon-box danger-icon-box">
                  <el-icon :size="18"><DeleteFilled /></el-icon>
                </div>
                <div>
                  <h3 class="panel-title danger-title">{{ t('personal.deregisterTitle') }}</h3>
                  <span class="panel-sub">{{ t('personal.deregisterSub') }}</span>
                </div>
              </div>
              <el-button
                  type="danger"
                  :plain="deleteClickCount === 0"
                  class="danger-action-btn"
                  @click="handleDeleteAccountClick"
              >
                <el-icon style="margin-right: 4px"><Warning /></el-icon>
                {{ deleteClickCount === 0 ? t('personal.requestDeregisterBtn') : t('personal.requestDeregisterConfirmBtn') }}
              </el-button>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
    </template>

    <!-- ================= 弹窗 1：编辑个人基本资料 ================= -->
    <el-dialog
        v-model="data.formVisible"
        :title="t('personal.editDialogTitle')"
        width="min(calc(540px * var(--app-font-scale, 1)), 92vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <el-form
          ref="formRef"
          :rules="rules"
          :model="editForm"
          style="padding: 8px 16px 0 12px;"
          label-position="right"
          label-width="118px"
      >
        <el-upload
            class="avatar-uploader"
            :action="uploadActionUrl"
            :headers="{ token: data.user.token }"
            :show-file-list="false"
            :on-success="handleDialogAvatarSuccess"
        >
          <img
              v-if="editForm.avatar"
              :src="editForm.avatar"
              :alt="t('personal.editDialogAvatarAlt')"
              class="avatar"
              @error="handleImageError"
          />
          <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
        </el-upload>
        <el-form-item :label="t('personal.fields.username')" prop="username">
          <el-input v-model="editForm.username" disabled />
        </el-form-item>
        <el-form-item :label="t('personal.editDialogDisplayNickname')" prop="nickname">
          <el-input v-model="editForm.nickname" :placeholder="t('personal.editDialogNicknamePh')" clearable />
        </el-form-item>
        <el-form-item :label="t('personal.fields.phone')" prop="phone">
          <el-input v-model="editForm.phone" :placeholder="t('personal.editDialogPhonePh')" clearable />
        </el-form-item>
        <el-form-item :label="t('personal.fields.email')" prop="email">
          <el-input v-model="editForm.email" :placeholder="t('personal.editDialogEmailPh')" clearable />
        </el-form-item>
        <template v-if="data.user.role === 'USER'">
          <el-form-item :label="t('personal.fields.gender')" prop="sex">
            <el-radio-group v-model="editForm.sex">
              <el-radio value="男">
                <el-icon style="padding-right: 4px"><Male /></el-icon>{{ t('personal.editDialogMale') }}
              </el-radio>
              <el-radio value="女">
                <el-icon style="padding-right: 4px"><Female /></el-icon>{{ t('personal.editDialogFemale') }}
              </el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item :label="t('personal.fields.birthday')" prop="birth">
            <el-date-picker
                style="width: 100%"
                v-model="editForm.birth"
                type="date"
                :placeholder="t('personal.editDialogBirthPh')"
                format="YYYY/MM/DD"
                value-format="YYYY-MM-DD"
                clearable
            />
          </el-form-item>
          <el-form-item :label="t('personal.fields.bio')" prop="descriptiontext">
            <el-input
                v-model="editForm.descriptiontext"
                :placeholder="t('personal.editDialogBioPh')"
                type="textarea"
                :autosize="{ minRows: 2, maxRows: 4 }"
                maxlength="200"
                show-word-limit
            />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="data.formVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" @click="updateUserProfile">{{ t('personal.editDialogSaveBtn') }}</el-button>
      </template>
    </el-dialog>

    <!-- ================= 弹窗 2：修改登录密码（整合在个人中心内部，无需独立子页面） ================= -->
    <el-dialog
        v-model="pwdDialogVisible"
        :title="t('personal.pwdDialogTitle')"
        width="min(calc(460px * var(--app-font-scale, 1)), 92vw)"
        :close-on-click-modal="false"
        append-to-body
        destroy-on-close
    >
      <div class="pwd-dialog-tip">
        <el-icon><Lock /></el-icon>
        <span>{{ t('personal.pwdDialogTip') }}</span>
      </div>
      <el-form
          ref="pwdFormRef"
          :model="pwdForm"
          :rules="pwdRules"
          label-position="top"
          style="padding: 4px 8px 0 8px"
      >
        <el-form-item :label="t('personal.oldPwdLabel')" prop="pwd">
          <el-input
              v-model="pwdForm.pwd"
              type="password"
              show-password
              :placeholder="t('personal.oldPwdPh')"
              autocomplete="current-password"
          />
        </el-form-item>
        <el-form-item :label="t('personal.newPwdLabel')" prop="newPwd">
          <el-input
              v-model="pwdForm.newPwd"
              type="password"
              show-password
              :placeholder="t('personal.newPwdPh')"
              autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item :label="t('personal.confirmPwdLabel')" prop="confirmPwd">
          <el-input
              v-model="pwdForm.confirmPwd"
              type="password"
              show-password
              :placeholder="t('personal.confirmPwdPh')"
              autocomplete="new-password"
              @keydown.enter.prevent="submitPwdChange"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submittingPwd" @click="submitPwdChange">
          {{ t('personal.pwdDialogSubmitBtn') }}
        </el-button>
      </template>
    </el-dialog>

    <!-- ================= 弹窗 3：注销账户安全验证弹窗 ================= -->
    <el-dialog
        v-model="deleteAccountDialogVisible"
        :title="t('personal.deregisterDialogTitle')"
        width="min(calc(440px * var(--app-font-scale, 1)), 92vw)"
        align-center
        append-to-body
        destroy-on-close
    >
      <div style="margin-bottom: 14px;">
        <el-alert
            :title="t('personal.deregisterDialogAlert')"
            type="warning"
            :closable="false"
            show-icon
        />
      </div>
      <el-form label-position="top">
        <el-form-item :label="t('personal.deregisterPwdLabel')">
          <el-input
              v-model="deleteAccountPwd"
              type="password"
              :placeholder="t('personal.deregisterPwdPh')"
              show-password
              autocomplete="current-password"
              @keydown.enter.prevent="submitDeleteAccount"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px;">
          <el-button @click="deleteAccountDialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button
              type="danger"
              :loading="submittingDeleteAccount"
              :disabled="!deleteAccountPwd.trim()"
              @click="submitDeleteAccount"
          >
            {{ t('personal.deregisterSubmitBtn') }}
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
import { computed, nextTick, onMounted, reactive, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute, useRouter } from "vue-router";
import request from "@/utils/request.js";
import { buildApiUrl } from "@/utils/apiBase.js";

const uploadActionUrl = buildApiUrl('/files/upload');
import { ElMessage } from "element-plus";
import defaultAvatar from "@/assets/avatar.jpg";
import { IMAGE_FALLBACK_SRC, handleImageError } from "@/utils/imageFallback.js";
import { useThemePalette } from "@/utils/theme.js";

import { validatePasswordRule, validatePhoneRule, validateEmailRule } from "@/utils/validator.js";
import { getStoredLoginUser, updateStoredLoginUser } from "@/utils/auth.js";
import { currentLocaleRef, localePrefsRef, setAppLocale } from "@/i18n/index.js";
import { translateGender, translateZodiac } from "@/i18n/enums.js";
import {
  LOCALE_OPTIONS,
  SUPPORTED_CURRENCIES,
  SUPPORTED_DATE_FORMATS,
  formatCurrencyAmount,
  formatLocalizedDate,
  saveLocalePrefsToServer
} from "@/utils/localePrefs.js";
import FlagIcon from "@/components/FlagIcon.vue";
import PageSkeleton from "@/components/PageSkeleton.vue";
import PersonalActivityCard from "@/components/PersonalActivityCard.vue";
import { useSkeletonBuffer } from "@/composables/useSkeletonBuffer.js";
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

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const emit = defineEmits(["updateUser"]);
const { fontSizePresets, activeFontSize: currentFontSize, applyGlobalFontSize } = useThemePalette();
const { logoutWithSplash } = useAuthTransition();
const { showSkeleton, wrapLoad } = useSkeletonBuffer();

const savingRegionPrefs = ref(false);
const regionSyncStatusText = ref("");
const regionSyncedToCloud = ref(true);

const regionPreviewCurrency = computed(() =>
  formatCurrencyAmount(localePrefsRef.value.currency === "JPY" ? 12345 : 12345.67, localePrefsRef.value)
);
const regionPreviewDate = computed(() => formatLocalizedDate(new Date(), localePrefsRef.value));

const handleRegionLocaleChange = async (val) => {
  savingRegionPrefs.value = true;
  try {
    await setAppLocale(val, { requestClient: request });
    regionSyncedToCloud.value = true;
    regionSyncStatusText.value = t("personal.regionSynced");
  } catch {
    regionSyncedToCloud.value = false;
    regionSyncStatusText.value = t("personal.regionLocalOnly");
  } finally {
    savingRegionPrefs.value = false;
  }
};

const persistRegionPatch = async (patch) => {
  savingRegionPrefs.value = true;
  try {
    const res = await saveLocalePrefsToServer(request, patch);
    regionSyncedToCloud.value = Boolean(res?.synced);
    regionSyncStatusText.value = res?.synced ? t("personal.regionSynced") : t("personal.regionLocalOnly");
  } finally {
    savingRegionPrefs.value = false;
  }
};

const handleRegionDateFormatChange = (val) => {
  persistRegionPatch({ dateFormat: val });
};

const handleRegionCurrencyChange = (val) => {
  persistRegionPatch({ currency: val });
};

const handleFontSizeChange = (val) => {
  applyGlobalFontSize(val);
  ElMessage.success(t("personal.fontSizeChanged", { label: t(`theme.fontSizes.${val}`) }));
};

const data = reactive({
  user: getStoredLoginUser(),
  form: {},
  formVisible: false
});

const rules = computed(() => ({
  username: [{ required: true, message: t("personal.editDialogUsernameRequired"), trigger: "blur" }],
  phone: [{ validator: validatePhoneRule, trigger: "blur" }],
  email: [{ validator: validateEmailRule, trigger: "blur" }]
}));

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
  if (data.user.perm === 15) return t("nav.superAdminRole");
  if (data.user.perm >= 10) return t("nav.adminRole");
  return t("nav.userRole");
});

// 手机号与邮箱隐私脱敏展示
const maskPhone = (phone) => {
  if (!phone) return t("personal.phoneNotBound");
  const str = String(phone).trim();
  if (str.length >= 7) {
    return str.slice(0, 3) + "****" + str.slice(-4);
  }
  return str;
};

const maskEmail = (email) => {
  if (!email) return t("personal.emailNotBound");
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
    { name: "摩羯座", symbol: "♑", range: "12.22-01.19", elementKey: "earth", test: (v) => v >= 1222 || v <= 119 },
    { name: "水瓶座", symbol: "♒", range: "01.20-02.18", elementKey: "air", test: (v) => v >= 120 && v <= 218 },
    { name: "双鱼座", symbol: "♓", range: "02.19-03.20", elementKey: "water", test: (v) => v >= 219 && v <= 320 },
    { name: "白羊座", symbol: "♈", range: "03.21-04.19", elementKey: "fire", test: (v) => v >= 321 && v <= 419 },
    { name: "金牛座", symbol: "♉", range: "04.20-05.20", elementKey: "earth", test: (v) => v >= 420 && v <= 520 },
    { name: "双子座", symbol: "♊", range: "05.21-06.21", elementKey: "air", test: (v) => v >= 521 && v <= 621 },
    { name: "巨蟹座", symbol: "♋", range: "06.22-07.22", elementKey: "water", test: (v) => v >= 622 && v <= 722 },
    { name: "狮子座", symbol: "♌", range: "07.23-08.22", elementKey: "fire", test: (v) => v >= 723 && v <= 822 },
    { name: "处女座", symbol: "♍", range: "08.23-09.22", elementKey: "earth", test: (v) => v >= 823 && v <= 922 },
    { name: "天秤座", symbol: "♎", range: "09.23-10.23", elementKey: "air", test: (v) => v >= 923 && v <= 1023 },
    { name: "天蝎座", symbol: "♏", range: "10.24-11.22", elementKey: "water", test: (v) => v >= 1024 && v <= 1122 },
    { name: "射手座", symbol: "♐", range: "11.23-12.21", elementKey: "fire", test: (v) => v >= 1123 && v <= 1221 }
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
  if (!url) return Promise.resolve();

  return request.get(url).then((res) => {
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
      ElMessage.success(t("personal.avatarUpdated"));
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
        ElMessage.success(t("personal.saveProfileSuccess"));
        loadProfile();
        syncLocalStorageUser(editForm);
        data.formVisible = false;
      } else {
        ElMessage.error(res.msg || t("personal.saveProfileFailed"));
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
    ElMessage.warning(t("personal.fetchModelsNeedKey"));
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
        modelsFetchError.value = t("personal.fetchModelsEmpty");
        ElMessage.warning(modelsFetchError.value);
      } else {
        if (!aiPrefs.modelId) {
          aiPrefs.modelId = models[0].id;
        }
        ElMessage.success(t("personal.fetchModelsOk", { count: models.length }));
      }
    } else {
      modelsFetchError.value = res.msg || t("personal.fetchModelsFailed");
      ElMessage.error(modelsFetchError.value);
    }
  } catch (e) {
    modelsFetchError.value = t("personal.fetchModelsNetError");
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
        ElMessage.error(keyRes.msg || t("personal.saveKeyFailed"));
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
      ElMessage.success(trimmedKey ? t("personal.saveKeyAndConfigSuccess") : t("personal.saveApiSuccess"));
    } else {
      ElMessage.error(prefRes.msg || t("personal.saveConfigFailed"));
    }
  } finally {
    savingAiConfig.value = false;
  }
};

const clearStoredApiKey = async () => {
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
      ElMessage.success(t("personal.clearApiSuccess"));
    } else {
      ElMessage.error(res.msg || t("personal.clearKeyFailed"));
    }
  } finally {
    savingKey.value = false;
  }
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
    ElMessage.warning(t('personal.deregisterDoubleClickWarn'));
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
    ElMessage.warning(t('personal.deregisterMissingPwdWarn'));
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
        hint: t('personal.deregisterCoolingHint'),
        onAfterReveal: () => {
          ElMessage.success(t('personal.deregisterCoolingSuccess'));
        }
      });
    } else {
      ElMessage.error(res.msg || t('personal.deregisterFailed'));
    }
  } catch (err) {
    submittingDeleteAccount.value = false;
    ElMessage.error(err?.response?.data?.msg || t('personal.deregisterNetError'));
  }
};

const pwdDialogVisible = ref(false);
const submittingPwd = ref(false);
const activeSessionCount = ref(0);

const goToSessionsPage = () => {
  router.push("/main/sessions");
};

const loadLoginSessions = async () => {
  try {
    const res = await request.get("/auth/sessions");
    if (res.code === 200) {
      if (typeof res.data?.activeCount === "number") {
        activeSessionCount.value = res.data.activeCount;
      } else {
        const list = Array.isArray(res.data?.list) ? res.data.list : [];
        activeSessionCount.value = list.filter((item) => item?.status === "ACTIVE").length;
      }
    }
  } catch {
    // 忽略统计加载失败，保留默认计数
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
    callback(new Error(t("personal.pwdConfirmRequired")));
  } else if (value !== pwdForm.newPwd) {
    callback(new Error(t("personal.pwdConfirmMismatch")));
  } else {
    callback();
  }
};

const pwdRules = computed(() => ({
  pwd: [{ required: true, message: t("personal.pwdOldRequired"), trigger: "blur" }],
  newPwd: [
    { required: true, message: t("personal.pwdNewRequired"), trigger: "blur" },
    { validator: validatePasswordRule, trigger: "blur" }
  ],
  confirmPwd: [{ validator: validateConfirmPwd, trigger: "blur" }]
}));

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
            hint: t("personal.pwdUpdatingHint"),
            onAfterReveal: () => {
              ElMessage.success(t("personal.updatePwdSuccess"));
            }
          });
        } else {
          ElMessage.error(res.msg || t("personal.pwdUpdateFailed"));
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

const scrollToRegionIfNeeded = () => {
  if (route.hash === "#region-settings") {
    nextTick(() => {
      document.getElementById("region-settings")?.scrollIntoView({ behavior: "smooth", block: "center" });
    });
  }
};

watch(() => route.hash, scrollToRegionIfNeeded);

onMounted(() => {
  applyGlobalFontSize(currentFontSize.value);
  wrapLoad(() => Promise.all([loadProfile(), loadAiPreferences(), loadLoginSessions()])).then(() => {
    scrollToRegionIfNeeded();
  });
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
  min-width: calc(108px * var(--app-font-scale, 1));
  height: calc(36px * var(--app-font-scale, 1));
  padding: 0 calc(16px * var(--app-font-scale, 1));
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

.left-profile-stack {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.left-profile-stack.is-admin-stretch {
  height: 100%;
}

.profile-detail-panel {
  display: flex;
  flex-direction: column;
}

.profile-detail-panel.is-full-height {
  height: 100%;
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
  font-size: calc(13px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.ai-field-hint {
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 400;
  color: var(--el-text-color-secondary);
}

.ai-fetch-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.ai-model-select {
  flex: 1 1 240px;
  min-width: 0;
}

.ai-fetch-btn {
  flex-shrink: 0;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  border-radius: 10px !important;
  font-weight: 600;
}

.ai-config-stack :deep(.el-input__wrapper),
.ai-config-stack :deep(.el-select__wrapper) {
  min-height: calc(36px * var(--app-font-scale, 1)) !important;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  padding: 0 calc(12px * var(--app-font-scale, 1)) !important;
}

.ai-config-stack :deep(.el-input__inner),
.ai-config-stack :deep(.el-input__inner::placeholder),
.ai-config-stack :deep(.el-select__placeholder),
.ai-config-stack :deep(.el-select__selected-item) {
  font-size: calc(14px * var(--app-font-scale, 1)) !important;
  line-height: 1.4 !important;
}

.ai-config-stack :deep(.el-input__icon),
.ai-config-stack :deep(.el-select__caret) {
  font-size: calc(14px * var(--app-font-scale, 1)) !important;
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
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-color-danger);
}

.ai-effort-pills {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.ai-effort-pill {
  min-height: calc(36px * var(--app-font-scale, 1));
  padding: calc(4px * var(--app-font-scale, 1)) calc(6px * var(--app-font-scale, 1));
  border-radius: calc(10px * var(--app-font-scale, 1));
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--el-bg-color);
  color: var(--el-text-color-regular);
  font-size: calc(13.5px * var(--app-font-scale, 1));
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
  font-size: calc(16px * var(--app-font-scale, 1));
  font-weight: 700;
}

.panel-sub {
  font-size: calc(12px * var(--app-font-scale, 1));
  color: var(--el-text-color-secondary);
}

.info-tiles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, calc(220px * var(--app-font-scale, 1))), 1fr));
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

.zodiac-tile .tile-value {
  white-space: normal;
  line-height: 1.38;
  word-break: break-word;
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
  white-space: normal;
  word-break: normal;
  overflow-wrap: break-word;
  line-height: 1.4;
}

.tile-value.email-tile-value {
  font-size: clamp(13px, calc(13.2px * var(--app-font-scale, 1)), 15.2px) !important;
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
  font-size: calc(13.5px * var(--app-font-scale, 1));
  font-weight: 700;
  color: var(--el-text-color-primary);
  margin-bottom: 4px;
}

.vault-sub-line {
  font-size: calc(12px * var(--app-font-scale, 1));
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.vault-input-area {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.vault-panel {
  container-type: inline-size;
  container-name: vaultPanel;
}

.vault-panel-head {
  flex-wrap: wrap;
  gap: 10px 12px;
}

.vault-panel-head .panel-title-group {
  min-width: 0;
  flex: 1 1 auto;
}

.vault-title-text {
  min-width: 0;
}

.vault-head-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-left: auto;
  flex-shrink: 0;
  white-space: nowrap;
}

.vault-head-actions :deep(.vault-head-btn) {
  height: calc(32px * var(--app-font-scale, 1));
  padding: 0 calc(11px * var(--app-font-scale, 1));
  border-radius: 9px !important;
  font-weight: 600;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  margin: 0 !important;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.vault-head-actions :deep(.vault-btn-label) {
  margin-left: 5px;
}

.vault-head-actions :deep(.vault-save-btn) {
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.25);
}

.vault-head-actions :deep(.vault-head-btn:hover:not(:disabled)) {
  transform: translateY(-1px);
}

@container vaultPanel (max-width: 300px) {
  .vault-head-actions :deep(.vault-head-btn) {
    width: calc(32px * var(--app-font-scale, 1));
    min-width: calc(32px * var(--app-font-scale, 1));
    padding: 0;
    justify-content: center;
  }

  .vault-head-actions :deep(.vault-btn-label) {
    display: none;
  }
}

@media (max-width: 600px) {
  .profile-hero-card {
    padding: 20px 18px;
  }

  .hero-main-row {
    gap: 16px;
  }

  .hero-cta-column {
    width: 100%;
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  .hero-btn {
    width: 100%;
    min-width: 0;
  }
}

@media (max-width: 540px) {
  .vault-head-actions :deep(.vault-head-btn) {
    width: calc(32px * var(--app-font-scale, 1));
    min-width: calc(32px * var(--app-font-scale, 1));
    padding: 0;
    justify-content: center;
  }

  .vault-head-actions :deep(.vault-btn-label) {
    display: none;
  }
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

.sessions-icon-box {
  background: rgba(14, 165, 233, 0.12) !important;
  color: #0284c7 !important;
}

/* ==================== 方案 B：语言与地区设置卡片 ==================== */
.region-settings-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.region-panel-head {
  margin-bottom: 0;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--table-border-color, #d3e1f4);
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

html.dark .region-panel-head {
  border-bottom-color: var(--table-border-color, #1e2c46);
}

.region-icon-box {
  background: rgba(59, 130, 246, 0.12) !important;
  color: var(--el-color-primary, #1677ff) !important;
}

.region-sync-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: #059669;
  background: rgba(16, 185, 129, 0.12);
  border: 1px solid rgba(16, 185, 129, 0.25);
  white-space: nowrap;
}

html.dark .region-sync-pill {
  color: #34d399;
  background: rgba(16, 185, 129, 0.14);
}

.region-sync-pill .sync-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.region-sync-pill.is-local {
  color: #d97706;
  background: rgba(245, 158, 11, 0.12);
  border-color: rgba(245, 158, 11, 0.28);
}

.region-controls-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

@media (max-width: 780px) {
  .region-controls-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.region-field-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.region-field-label {
  font-size: calc(12px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.region-select {
  width: 100%;
}

.region-lang-option {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.region-preview-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px dashed rgba(var(--theme-rgb), 0.3);
}

html.dark .region-preview-bar {
  background: var(--table-row-alt-bg, #101829);
  border-color: rgba(var(--theme-rgb), 0.32);
}

.region-preview-label {
  font-size: calc(11.5px * var(--app-font-scale, 1));
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.region-preview-values {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: calc(12.5px * var(--app-font-scale, 1));
  color: var(--el-text-color-primary);
}

.preview-chip {
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(var(--theme-rgb), 0.08);
}

.preview-chip.is-money {
  color: var(--el-color-primary);
  font-weight: 700;
}
</style>