/** 웹은 개발 중 화면 확인용이라 탭을 닫으면 로그인이 풀리는 저장소를 쓴다. */
const KEY = 'mytime.token';

export const tokenStore = {
  read: async () => sessionStorage.getItem(KEY),
  write: async (token: string) => sessionStorage.setItem(KEY, token),
  clear: async () => sessionStorage.removeItem(KEY),
};
