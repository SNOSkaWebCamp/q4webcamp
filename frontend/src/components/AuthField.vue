<script setup lang="ts">
defineOptions({ inheritAttrs: false });

defineProps<{
  label: string;
  modelValue: string;
  invalid?: boolean;
  error?: string;
}>();

const emit = defineEmits<{ "update:modelValue": [value: string] }>();
</script>

<template>
  <label class="field">
    <span>{{ label }}</span>
    <input
      v-bind="$attrs"
      :value="modelValue"
      :aria-invalid="invalid ? 'true' : undefined"
      @input="emit('update:modelValue', ($event.target as HTMLInputElement).value)"
    >
    <span v-if="error" class="field-error" role="alert">
      <span aria-hidden="true">ⓘ</span>
      {{ error }}
    </span>
  </label>
</template>
