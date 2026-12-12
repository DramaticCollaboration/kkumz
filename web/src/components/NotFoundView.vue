<template>
  <section class="not-found-wrap">
    <div class="not-found-card">
      <span class="not-found-code">404</span>
      <h1 class="not-found-title">요청하신 페이지를 찾을 수 없습니다</h1>
      <p class="not-found-desc">
        입력하신 주소가 잘못되었거나, 삭제 또는 비공개 처리된 브랜드 페이지입니다.
        쇼케이스 피드에서 다른 브랜드 프로젝트를 탐색하거나 새 아이디어를 시작해 보세요.
      </p>
      <div class="not-found-actions">
        <router-link to="/feed" class="nf-btn nf-btn-primary">쇼케이스 피드로 이동</router-link>
        <router-link to="/lounge" class="nf-btn nf-btn-outline">팀빌딩 라운지 보기</router-link>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
// 404 Not Found recovery view for Kkumz web
</script>

<style scoped>
.not-found-wrap {
  min-height: 60vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px 16px;
}

.not-found-card {
  max-width: 520px;
  width: 100%;
  text-align: center;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 40px 28px;
}

.not-found-code {
  display: inline-block;
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.14em;
  color: #4f46e5;
  background: #eef2ff;
  padding: 4px 12px;
  border-radius: 999px;
}

.not-found-title {
  margin: 16px 0 10px;
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
}

.not-found-desc {
  margin: 0 0 24px;
  font-size: 14px;
  line-height: 1.65;
  color: #475569;
}

.not-found-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}

.nf-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 10px 18px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
}

.nf-btn-primary {
  background: #4f46e5;
  color: #ffffff;
}

.nf-btn-outline {
  border: 1px solid #cbd5e1;
  color: #334155;
  background: #ffffff;
}
</style>
