import * as SecureStore from 'expo-secure-store';

const KEY = 'mytime.token';

export const tokenStore = {
  read: () => SecureStore.getItemAsync(KEY),
  write: (token: string) => SecureStore.setItemAsync(KEY, token),
  clear: () => SecureStore.deleteItemAsync(KEY),
};
