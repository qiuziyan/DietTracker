<template>
  <router-view v-slot="{ Component }">
    <transition name="fade" mode="out-in">
      <component :is="Component" />
    </transition>
  </router-view>
  <nav v-if="!isLogin" class="tabbar">
    <router-link to="/diary" class="tab">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
        <path d="M4 11h16a8 8 0 0 1-16 0Z" />
        <path d="M9 7.5c0-1.2.9-1.6.9-2.5" />
        <path d="M14 7.5c0-1.2.9-1.6.9-2.5" />
      </svg>
      <span>饮食</span>
    </router-link>
    <router-link to="/me" class="tab">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
        <circle cx="12" cy="8" r="3.6" />
        <path d="M4.5 20c1.3-3.8 4.2-5.8 7.5-5.8s6.2 2 7.5 5.8" />
      </svg>
      <span>我的数据</span>
    </router-link>
  </nav>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const isLogin = computed(() => route.name === 'login')
</script>
