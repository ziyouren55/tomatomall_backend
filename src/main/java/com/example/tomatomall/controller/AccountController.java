package com.example.tomatomall.controller;

import com.example.tomatomall.exception.TomatoMallException;
import com.example.tomatomall.service.AccountService;
import com.example.tomatomall.service.SchoolVerificationService;
import com.example.tomatomall.util.TokenUtil;
import com.example.tomatomall.vo.accounts.AccountVO;
import com.example.tomatomall.vo.accounts.SchoolVerificationVO;
import com.example.tomatomall.vo.accounts.UserSchoolVO;
import com.example.tomatomall.vo.Response;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    @Resource
    AccountService accountService;

    @Resource
    SchoolVerificationService schoolVerificationService;

    @Resource
    TokenUtil tokenUtil;

    /**
     * 获取用户详情
     */
    @GetMapping("/{username}")
    public Response<AccountVO> getUser(@PathVariable("username") String username) {
        return Response.buildSuccess(accountService.getUser(username));
    }

    /**
     * 返回包含学校认证信息的用户资料（前端用于"附近推荐"校验）
     */
    @GetMapping("/{username}/profile")
    public Response<Map<String, Object>> getUserProfile(@PathVariable("username") String username) {
        com.example.tomatomall.vo.accounts.AccountVO account = accountService.getUser(username);
        com.example.tomatomall.vo.accounts.UserSchoolVO school = accountService.getUserSchool(username);
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("account", account);
        payload.put("school", school);
        return Response.buildSuccess(payload);
    }

    /**
     * 根据用户ID获取用户详情（公开，用于前端根据 merchantId 跳转到用户名页面）
     */
    @GetMapping("/id/{id}")
    public Response<AccountVO> getUserById(@PathVariable("id") Integer id) {
        return Response.buildSuccess(accountService.getUserById(id));
    }
    /**
     * 返回单独的学校认证信息（按用户名或按ID）
     */
    @GetMapping("/{username}/school")
    public Response<UserSchoolVO> getUserSchool(@PathVariable("username") String username) {
        return Response.buildSuccess(accountService.getUserSchool(username));
    }

    @GetMapping("/id/{id}/school")
    public Response<UserSchoolVO> getUserSchoolById(@PathVariable("id") Integer id) {
        return Response.buildSuccess(accountService.getUserSchoolById(id));
    }

    @GetMapping("/id/{id}/profile")
    public Response<Map<String, Object>> getUserProfileById(@PathVariable("id") Integer id) {
        com.example.tomatomall.vo.accounts.AccountVO account = accountService.getUserById(id);
        com.example.tomatomall.vo.accounts.UserSchoolVO school = accountService.getUserSchoolById(id);
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("account", account);
        payload.put("school", school);
        return Response.buildSuccess(payload);
    }

    /**
     * 创建新的用户
     */
    @PostMapping()
    public Response<String> createUser(@RequestBody AccountVO accountVO) {
        return Response.buildSuccess(accountService.register(accountVO));
    }

    /**
     * 更新用户信息
     */
    @PutMapping()
    public Response<AccountVO> updateUser(@RequestBody AccountVO accountVO) {
        return Response.buildSuccess(accountService.updateUser(accountVO));
    }

    /**
     * 登录
     */
    @PostMapping("/login")
    public Response<String> login(@RequestBody AccountVO accountVO) {
        return Response.buildSuccess(accountService.login(accountVO));
    }

    /**
     * 验证token有效性（轻量级接口，用于前端状态检查）
     */
    @PostMapping("/validate-token")
    public Response<Boolean> validateToken(@RequestHeader("token") String token) {
        boolean isValid = tokenUtil.verifyToken(token);
        return Response.buildSuccess(isValid);
    }

    /**
     * 获取当前登录用户信息（从token中解析）
     */
    @GetMapping("/current-user")
    public Response<AccountVO> getCurrentUser(@RequestHeader("token") String token) {
        // 从token中获取用户ID，然后查询用户信息
        Integer userId = tokenUtil.getUserId(token);
        if (userId == null) {
            throw TomatoMallException.notLogin();
        }

        return Response.buildSuccess(accountService.getUserById(userId));
    }

    /**
     * 用户登出
     */
    @PostMapping("/logout")
    public Response<String> logout(@RequestHeader("token") String token) {
        tokenUtil.invalidateToken(token);
        return Response.buildSuccess("登出成功");
    }

    /**
     * 提交学校认证（当前登录用户）
     */
    @PostMapping("/school-verification")
    public Response<SchoolVerificationVO> submitSchoolVerification(@RequestBody SchoolVerificationVO vo) {
        return Response.buildSuccess(schoolVerificationService.submit(vo));
    }

    /**
     * 查询某用户的学校认证状态
     */
    @GetMapping("/{username}/school-verification")
    public Response<SchoolVerificationVO> getSchoolVerification(@PathVariable("username") String username) {
        return Response.buildSuccess(schoolVerificationService.getByUsername(username));
    }
}
