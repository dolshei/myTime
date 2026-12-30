import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect, useState } from 'react';

import { AuthProvider, useAuth } from '@/lib/auth';

SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const [queryClient] = useState(() => new QueryClient());
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <StatusBar style="dark" />
        <Screens />
      </AuthProvider>
    </QueryClientProvider>
  );
}

/** 저장된 로그인을 확인할 때까지 시작 화면을 유지해 로그인 화면이 잠깐 보이는 것을 막는다. */
function Screens() {
  const { status } = useAuth();
  useEffect(() => {
    if (status !== 'loading') {
      SplashScreen.hide();
    }
  }, [status]);
  if (status === 'loading') {
    return null;
  }
  return (
    <Stack screenOptions={{ headerShown: false }}>
      <Stack.Protected guard={status === 'signedIn'}>
        <Stack.Screen name="(tabs)" />
        <Stack.Screen name="settings" />
        <Stack.Screen name="setup" />
        <Stack.Screen name="plan/[step]" />
        <Stack.Screen name="todo" options={{ presentation: 'modal' }} />
        <Stack.Screen name="fixed" options={{ presentation: 'modal' }} />
        <Stack.Screen name="record" options={{ presentation: 'modal' }} />
        <Stack.Screen name="block" options={{ presentation: 'modal' }} />
      </Stack.Protected>
      <Stack.Protected guard={status === 'signedOut'}>
        <Stack.Screen name="(auth)" />
      </Stack.Protected>
    </Stack>
  );
}
