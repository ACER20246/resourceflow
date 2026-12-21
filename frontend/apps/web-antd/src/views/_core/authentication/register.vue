<script lang="ts" setup>
import type { VbenFormSchema } from '@vben/common-ui';
import type { Recordable } from '@vben/types';

import { computed, h, ref } from 'vue';
import { useRouter } from 'vue-router';

import { AuthenticationRegister, z } from '@vben/common-ui';
import { LOGIN_PATH } from '@vben/constants';
import { $t } from '@vben/locales';

import { message } from 'ant-design-vue';

import { registerApi } from '#/api';

defineOptions({ name: 'Register' });

const router = useRouter();
const loading = ref(false);

const formSchema = computed((): VbenFormSchema[] => {
  return [
    {
      component: 'VbenInput',
      componentProps: {
        maxlength: 16,
        placeholder: $t('authentication.usernameTip'),
      },
      fieldName: 'username',
      label: $t('authentication.username'),
      rules: z
        .string()
        .trim()
        .min(1, { message: $t('authentication.usernameTip') })
        .max(16, { message: '用户名长度不能超过 16 个字符' }),
    },
    {
      component: 'VbenInput',
      componentProps: {
        maxlength: 16,
        placeholder: '学号 / 工号（选填，最多 16 位）',
      },
      fieldName: 'studentNumber',
      label: '学号 / 工号',
      rules: z
        .string()
        .trim()
        .max(16, { message: '学号长度不能超过 16 个字符' })
        .optional()
        .or(z.literal('')),
    },
    {
      component: 'VbenInput',
      componentProps: {
        maxlength: 11,
        placeholder: '手机号（选填）',
      },
      fieldName: 'phone',
      label: '手机号',
      rules: z
        .string()
        .trim()
        .max(20, { message: '手机号长度不能超过 20 个字符' })
        .regex(/^$|^1[3-9]\d{9}$/, { message: '手机号格式不正确' })
        .optional()
        .or(z.literal('')),
    },
    {
      component: 'VbenInputPassword',
      componentProps: {
        maxlength: 20,
        passwordStrength: true,
        placeholder: $t('authentication.password'),
      },
      fieldName: 'password',
      label: $t('authentication.password'),
      renderComponentContent() {
        return {
          strengthText: () => $t('authentication.passwordStrength'),
        };
      },
      rules: z
        .string()
        .min(6, { message: '密码长度必须在 6 到 20 个字符之间' })
        .max(20, { message: '密码长度必须在 6 到 20 个字符之间' }),
    },
    {
      component: 'VbenInputPassword',
      componentProps: {
        placeholder: $t('authentication.confirmPassword'),
      },
      dependencies: {
        rules(values) {
          const { password } = values;
          return z
            .string({ error: $t('authentication.passwordTip') })
            .min(1, { message: $t('authentication.passwordTip') })
            .refine((value) => value === password, {
              message: $t('authentication.confirmPasswordTip'),
            });
        },
        triggerFields: ['password'],
      },
      fieldName: 'confirmPassword',
      label: $t('authentication.confirmPassword'),
    },
    {
      component: 'VbenCheckbox',
      fieldName: 'agreePolicy',
      renderComponentContent: () => ({
        default: () =>
          h('span', [
            $t('authentication.agree'),
            h(
              'a',
              {
                class: 'vben-link ml-1 ',
                href: '',
              },
              `${$t('authentication.privacyPolicy')} & ${$t('authentication.terms')}`,
            ),
          ]),
      }),
      rules: z.boolean().refine((value) => !!value, {
        message: $t('authentication.agreeTip'),
      }),
    },
  ];
});

async function handleSubmit(value: Recordable<any>) {
  const username = String(value.username ?? '').trim();
  const password = String(value.password ?? '');
  const phone = typeof value.phone === 'string' ? value.phone.trim() : '';
  const studentNumber =
    typeof value.studentNumber === 'string' ? value.studentNumber.trim() : '';

  loading.value = true;
  try {
    await registerApi({
      password,
      ...(phone ? { phone } : {}),
      ...(studentNumber ? { studentNumber } : {}),
      username,
    });
    message.success('注册成功，请登录');
    await router.push(LOGIN_PATH);
  } catch {
    // 错误提示由全局响应拦截器统一处理
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <AuthenticationRegister
    :form-schema="formSchema"
    :loading="loading"
    @submit="handleSubmit"
  />
</template>
